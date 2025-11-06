package backend.services;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import backend.models.Order;
import backend.models.OrderState;
import backend.models.NodeMetrics;

import backend.system.DistributedSystem;

/**
 * NodeServiceImpl - Implements the behavior of each distributed node.
 * Handles:
 * - Order replication & state updates
 * - Leader election (Bully + Ring)
 * - Failure recovery & synchronization
 * - Metrics collection & Lamport clock synchronization
 */
public class NodeServiceImpl extends UnicastRemoteObject implements NodeService {

   private final int nodeId;
   private boolean isLeader;
   private int lamportClock;
   private final Map<String, Order> orderMap;
   private final DistributedSystem system;
   private final NodeMetrics metrics;
   private final ScheduledExecutorService scheduler;
   private final ETAPredictor etaPredictor;

   public NodeServiceImpl(int nodeId, DistributedSystem system) throws RemoteException {
      super();
      this.nodeId = nodeId;
      this.isLeader = false;
      this.lamportClock = 0;
      this.orderMap = new ConcurrentHashMap<>();
      this.system = system;
      this.metrics = new NodeMetrics(nodeId);
      this.etaPredictor = new ETAPredictor();
      this.scheduler = Executors.newScheduledThreadPool(2);

      startOrderProcessor();
      startMetricsCollector();
   }

   /* ========================= CORE ORDER HANDLING ========================= */

   private void startOrderProcessor() {
      scheduler.scheduleAtFixedRate(() -> {
         try {
            processOrders();
         } catch (Exception e) {
            System.err.println("Node " + nodeId + " order processing error: " + e.getMessage());
         }
      }, 5, 5, TimeUnit.SECONDS);
   }

   private void startMetricsCollector() {
      scheduler.scheduleAtFixedRate(this::updateMetrics, 1, 1, TimeUnit.SECONDS);
   }

   private synchronized void processOrders() throws RemoteException {
      List<Order> activeOrders = getActiveOrders();

      for (Order order : activeOrders) {
         if (order.getAssignedNodeId() == nodeId && !order.getState().isFinal()) {
            long elapsed = System.currentTimeMillis() - order.getLastUpdatedTimestamp();

            if (shouldProgressState(order, elapsed)) {
               OrderState nextState = order.getState().nextState();
               lamportClock++;
               order.updateState(nextState, nodeId, lamportClock);

               System.out.printf("Node %d: Order %s -> %s [Clock: %d]%n",
                     nodeId, order.getOrderId(), nextState, lamportClock);

               if (isLeader) {
                  broadcastStateChange(order.getOrderId(), nextState, lamportClock);
               }

               metrics.incrementOrdersProcessed();
            }
         }
      }
   }

   private boolean shouldProgressState(Order order, long elapsed) {
      OrderState state = order.getState();
      if (state == null)
         return false;

      switch (state) {
         case RECEIVED:
            return elapsed > 3000; // 3s to start preparing
         case PREPARING:
            return elapsed > 10000; // 10s to prepare
         case OUT_FOR_DELIVERY:
            return elapsed > 15000; // 15s for delivery
         default:
            return false;
      }
   }

   /* ========================= REPLICATION & STATE ========================= */

   @Override
   public synchronized void replicateOrder(Order order, int senderClock) throws RemoteException {
      lamportClock = Math.max(lamportClock, senderClock) + 1;

      if (!orderMap.containsKey(order.getOrderId())) {
         orderMap.put(order.getOrderId(), order);

         if (order.getEstimatedDeliveryTime() == null) {
            long eta = etaPredictor.predictETA(order);
            order.setEstimatedDeliveryTime(eta);
         }

         metrics.incrementOrdersReceived();
         System.out.printf("Node %d: Replicated order %s from Node %d [Clock: %d]%n",
               nodeId, order.getOrderId(), order.getCreatedByNodeId(), lamportClock);
      }
   }

   @Override
   public synchronized void updateOrderState(String orderId, OrderState newState, int senderClock)
         throws RemoteException {
      lamportClock = Math.max(lamportClock, senderClock) + 1;

      Order order = orderMap.get(orderId);
      if (order != null) {
         order.updateState(newState, nodeId, lamportClock);
         System.out.printf("Node %d: Updated order %s to %s [Clock: %d]%n",
               nodeId, orderId, newState, lamportClock);
      }
   }

   @Override
   public synchronized void syncOrders(List<Order> orders, int senderClock) throws RemoteException {
      lamportClock = Math.max(lamportClock, senderClock) + 1;
      for (Order order : orders) {
         orderMap.put(order.getOrderId(), order);
      }
      System.out.printf("Node %d: Synced %d orders [Clock: %d]%n", nodeId, orders.size(), lamportClock);
   }

   /* ========================= GETTERS ========================= */

   @Override
   public List<Order> getOrders() throws RemoteException {
      return new ArrayList<>(orderMap.values());
   }

   @Override
   public Order getOrderById(String orderId) throws RemoteException {
      return orderMap.get(orderId);
   }

   @Override
   public List<Order> getActiveOrders() throws RemoteException {
      return orderMap.values().stream()
            .filter(o -> o.getState() != null && !o.getState().isFinal())
            .collect(Collectors.toList());
   }

   @Override
   public int getNodeId() throws RemoteException {
      return nodeId;
   }

   @Override
   public boolean isLeader() throws RemoteException {
      return isLeader;
   }

   @Override
   public synchronized void setLeader(boolean isLeader) throws RemoteException {
      this.isLeader = isLeader;
      if (isLeader) {
         System.out.println(">>> Node " + nodeId + " is now the LEADER");
         recoverFromFailure();
      }
   }

   @Override
   public synchronized int getLamportClock() throws RemoteException {
      return lamportClock;
   }

   @Override
   public synchronized void updateLamportClock(int receivedClock) throws RemoteException {
      lamportClock = Math.max(lamportClock, receivedClock) + 1;
   }

   @Override
   public int getLoad() throws RemoteException {
      return (int) orderMap.values().stream()
            .filter(o -> o.getAssignedNodeId() == nodeId && !o.getState().isFinal())
            .count();
   }

   @Override
   public NodeMetrics getMetrics() throws RemoteException {
      return metrics;
   }

   /* ========================= STATE PROCESSING ========================= */

   @Override
   public synchronized void processNextState(String orderId) throws RemoteException {
      Order order = orderMap.get(orderId);
      if (order != null && !order.getState().isFinal()) {
         OrderState nextState = order.getState().nextState();
         lamportClock++;
         order.updateState(nextState, nodeId, lamportClock);

         if (isLeader) {
            broadcastStateChange(orderId, nextState, lamportClock);
         }
      }
   }

   @Override
   public void broadcastStateChange(String orderId, OrderState newState, int clock) throws RemoteException {
      for (NodeService node : system.getNodes()) {
         try {
            if (node.getNodeId() != nodeId) {
               node.updateOrderState(orderId, newState, clock);
            }
         } catch (Exception e) {
            System.err.println("Failed to broadcast to Node " + node.getNodeId());
         }
      }
   }

   /* ========================= FAILURE RECOVERY ========================= */

   @Override
   public void recoverFromFailure() throws RemoteException {
      System.out.println("Node " + nodeId + " starting failure recovery...");

      for (NodeService node : system.getNodes()) {
         try {
            if (node.getNodeId() != nodeId) {
               Map<String, Order> theirOrders = node.getOrderMap();
               for (Order order : theirOrders.values()) {
                  orderMap.putIfAbsent(order.getOrderId(), order);
               }
            }
         } catch (Exception e) {
            System.err.println("Failed to sync with Node " + node.getNodeId());
         }
      }

      List<Order> unfulfilledOrders = getActiveOrders();
      System.out.println("Node " + nodeId + " recovered " + unfulfilledOrders.size() + " active orders");
   }

   @Override
   public Map<String, Order> getOrderMap() throws RemoteException {
      return new HashMap<>(orderMap);
   }

   /* ========================= BULLY ELECTION ========================= */

   @Override
   public void startBullyElection() throws RemoteException {
      System.out.println("Node " + nodeId + " starting Bully election");
      lamportClock++;

      boolean receivedResponse = false;

      for (NodeService node : system.getNodes()) {
         try {
            if (node.getNodeId() > nodeId) {
               node.receiveBullyMessage("ELECTION", nodeId);
               receivedResponse = true;
            }
         } catch (Exception e) {
            // Node might be down
         }
      }

      if (!receivedResponse) {
         setLeader(true);
         announceVictory();
      }
   }

   @Override
   public void receiveBullyMessage(String messageType, int senderId) throws RemoteException {
      lamportClock++;

      switch (messageType) {
         case "ELECTION":
            System.out.println("Node " + nodeId + " received ELECTION from Node " + senderId);
            try {
               system.getNodeById(senderId).receiveBullyMessage("OK", nodeId);
            } catch (Exception ignored) {
            }
            startBullyElection();
            break;

         case "COORDINATOR":
            System.out.println("Node " + nodeId + " received COORDINATOR from Node " + senderId);
            setLeader(false);
            break;

         default:
            break;
      }
   }

   private void announceVictory() throws RemoteException {
      System.out.println("Node " + nodeId + " announcing COORDINATOR");
      for (NodeService node : system.getNodes()) {
         try {
            if (node.getNodeId() != nodeId) {
               node.receiveBullyMessage("COORDINATOR", nodeId);
            }
         } catch (Exception ignored) {
         }
      }
   }

   /* ========================= RING ELECTION ========================= */

   @Override
   public void startRingElection(int initiatorId) throws RemoteException {
      System.out.println("Node " + nodeId + " starting Ring election");
      lamportClock++;

      NodeService nextNode = system.getNextNode(nodeId);
      if (nextNode != null) {
         nextNode.receiveRingMessage(nodeId, true);
      }
   }

   @Override
   public void receiveRingMessage(int candidateId, boolean isElectionMessage) throws RemoteException {
      lamportClock++;

      NodeService nextNode = system.getNextNode(nodeId);
      if (nextNode == null)
         return;

      if (isElectionMessage) {
         int maxId = Math.max(nodeId, candidateId);
         if (nextNode.getNodeId() == candidateId) {
            nextNode.receiveRingMessage(maxId, false);
         } else {
            nextNode.receiveRingMessage(maxId, true);
         }
      } else {
         setLeader(nodeId == candidateId);
         if (nextNode.getNodeId() != candidateId) {
            nextNode.receiveRingMessage(candidateId, false);
         }
      }
   }

   /* ========================= SYSTEM UTILITIES ========================= */

   @Override
   public boolean ping() throws RemoteException {
      return true;
   }

   private void updateMetrics() {
      metrics.setCurrentLoad(orderMap.values().stream()
            .filter(o -> o.getAssignedNodeId() == nodeId && !o.getState().isFinal())
            .count());
      metrics.setTotalOrders(orderMap.size());
      metrics.setActiveOrders(orderMap.values().stream()
            .filter(o -> !o.getState().isFinal())
            .count());
   }

   public synchronized void incrementClock() {
      lamportClock++;
   }

   public void shutdown() {
      scheduler.shutdown();
   }
}
