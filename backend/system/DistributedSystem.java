package backend.system;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import backend.models.Order;
import backend.models.OrderBatch;
import backend.models.NodeMetrics;
import backend.models.Restaurant;
import backend.services.ETAPredictor;
import backend.services.NodeService;
import backend.services.NodeServiceImpl;

public class DistributedSystem {
   private List<NodeService> nodes;
   private int numberOfNodes;
   private int currentNodeIndex;
   private List<Restaurant> restaurants;
   private ScheduledExecutorService scheduler;
   private ETAPredictor etaPredictor;

   public DistributedSystem(int numberOfNodes) {
      this.numberOfNodes = numberOfNodes;
      this.nodes = new ArrayList<>();
      this.currentNodeIndex = 0;
      this.etaPredictor = new ETAPredictor();
      this.scheduler = Executors.newScheduledThreadPool(1);
      initializeRestaurants();
      startSyncScheduler();
   }

   public void initialize() throws Exception {
      Registry registry = LocateRegistry.getRegistry(1099);

      for (int i = 0; i < numberOfNodes; i++) {
         NodeServiceImpl node = new NodeServiceImpl(i, this);
         nodes.add(node);
         registry.rebind("FoodNode" + i, node);
         System.out.println("  ✓ Node " + i + " registered");
      }

      nodes.get(numberOfNodes - 1).setLeader(true);
      System.out.println("  ✓ Initial leader: Node " + (numberOfNodes - 1));
   }

   private void startSyncScheduler() {
      scheduler.scheduleAtFixedRate(() -> {
         try {
            synchronizeAllNodes();
         } catch (Exception e) {
            System.err.println("Sync error: " + e.getMessage());
         }
      }, 10, 10, TimeUnit.SECONDS);
   }

   private void synchronizeAllNodes() throws RemoteException {
      NodeService leader = getLeader();
      if (leader != null) {
         List<Order> leaderOrders = leader.getOrders();
         int leaderClock = leader.getLamportClock();

         for (NodeService node : nodes) {
            if (!node.isLeader()) {
               try {
                  node.syncOrders(leaderOrders, leaderClock);
               } catch (Exception e) {
                  System.err.println("Failed to sync Node " + node.getNodeId());
               }
            }
         }
      }
   }

   private void initializeRestaurants() {
      restaurants = new ArrayList<>();
      restaurants.add(new Restaurant("Pizza Palace", "Italian", 4.5, "30-40 min", 25));
      restaurants.add(new Restaurant("Burger Hub", "American", 4.2, "20-30 min", 20));
      restaurants.add(new Restaurant("Sushi Express", "Japanese", 4.7, "40-50 min", 35));
      restaurants.add(new Restaurant("Curry House", "Indian", 4.4, "35-45 min", 30));
      restaurants.add(new Restaurant("Taco Fiesta", "Mexican", 4.3, "25-35 min", 22));
      restaurants.add(new Restaurant("Dragon Wok", "Chinese", 4.6, "30-40 min", 28));
      restaurants.add(new Restaurant("Mediterranean Grill", "Mediterranean", 4.8, "35-45 min", 32));
      restaurants.add(new Restaurant("Thai Spice", "Thai", 4.5, "30-40 min", 27));
   }

   public List<Restaurant> getRestaurants() {
      return restaurants;
   }

   public List<NodeService> getNodes() {
      return nodes;
   }

   public NodeService getNodeById(int id) {
      if (id >= 0 && id < nodes.size()) {
         return nodes.get(id);
      }
      return null;
   }

   public NodeService getLeader() throws RemoteException {
      for (NodeService node : nodes) {
         if (node.isLeader()) {
            return node;
         }
      }
      return null;
   }

   public NodeService getNextNode(int currentId) {
      int nextId = (currentId + 1) % nodes.size();
      return nodes.get(nextId);
   }

   public NodeService getLeastLoadedNode() throws RemoteException {
      NodeService leastLoaded = nodes.get(0);
      int minLoad = leastLoaded.getLoad();

      for (NodeService node : nodes) {
         int load = node.getLoad();
         if (load < minLoad) {
            minLoad = load;
            leastLoaded = node;
         }
      }

      return leastLoaded;
   }

   public String placeOrder(String customerId, String restaurant, List<String> items,
         String address, double amount) throws RemoteException {
      NodeService leader = getLeader();
      if (leader == null) {
         throw new RemoteException("No leader available");
      }

      // Find least loaded node to assign order
      NodeService assignedNode = getLeastLoadedNode();

      Order order = new Order(customerId, restaurant, items, address, amount,
            assignedNode.getNodeId());

      // Predict ETA
      long eta = etaPredictor.predictETA(order);
      order.setEstimatedDeliveryTime(eta);

      int leaderClock = leader.getLamportClock() + 1;
      leader.updateLamportClock(leaderClock);
      leader.replicateOrder(order, leaderClock);

      System.out.println(String.format(
            "Leader (Node %d) received order: %s, assigned to Node %d [ETA: %d min]",
            leader.getNodeId(), order.getOrderId(), assignedNode.getNodeId(),
            eta / (60 * 1000)));

      // Replicate to all backup nodes
      for (NodeService node : nodes) {
         if (!node.isLeader()) {
            try {
               node.replicateOrder(order, leaderClock);
            } catch (Exception e) {
               System.err.println("Failed to replicate to Node " + node.getNodeId());
            }
         }
      }

      return order.getOrderId();
   }

   public OrderBatch placeBatchOrders(List<Map<String, Object>> orderRequests)
         throws RemoteException {
      String batchId = "BATCH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
      OrderBatch batch = new OrderBatch(batchId);

      System.out.println("Processing batch: " + batchId + " with " +
            orderRequests.size() + " orders");

      for (Map<String, Object> request : orderRequests) {
         try {
            String customerId = (String) request.get("customerId");
            String restaurant = (String) request.get("restaurant");
            @SuppressWarnings("unchecked")
            List<String> items = (List<String>) request.get("items");
            String address = (String) request.get("address");
            double amount = ((Number) request.get("amount")).doubleValue();

            String orderId = placeOrder(customerId, restaurant, items, address, amount);

            NodeService leader = getLeader();
            if (leader != null) {
               Order order = leader.getOrderById(orderId);
               if (order != null) {
                  batch.addOrder(order);
               }
            }

         } catch (Exception e) {
            System.err.println("Failed to process order in batch: " + e.getMessage());
            batch.recordFailure();
         }
      }

      System.out.println(String.format(
            "Batch %s completed: %d successful, %d failed",
            batchId, batch.getSuccessfulOrders(), batch.getFailedOrders()));

      return batch;
   }

   public List<Order> getAllOrders() throws RemoteException {
      NodeService leader = getLeader();
      if (leader != null) {
         return leader.getOrders();
      }
      return new ArrayList<>();
   }

   public Order getOrderById(String orderId) throws RemoteException {
      NodeService leader = getLeader();
      if (leader != null) {
         return leader.getOrderById(orderId);
      }
      return null;
   }

   public Map<String, Object> getSystemStatus() throws RemoteException {
      Map<String, Object> status = new HashMap<>();

      List<Map<String, Object>> nodeStatuses = new ArrayList<>();
      int totalOrders = 0;
      int activeOrders = 0;

      for (NodeService node : nodes) {
         Map<String, Object> nodeStatus = new HashMap<>();
         NodeMetrics metrics = node.getMetrics();

         nodeStatus.put("nodeId", node.getNodeId());
         nodeStatus.put("isLeader", node.isLeader());
         nodeStatus.put("lamportClock", node.getLamportClock());
         nodeStatus.put("load", node.getLoad());
         nodeStatus.put("totalOrders", metrics.getTotalOrders());
         nodeStatus.put("activeOrders", metrics.getActiveOrders());
         nodeStatus.put("ordersReceived", metrics.getOrdersReceived());
         nodeStatus.put("ordersProcessed", metrics.getOrdersProcessed());
         nodeStatus.put("uptime", metrics.getUptime());

         nodeStatuses.add(nodeStatus);
         totalOrders += metrics.getTotalOrders();
         activeOrders += metrics.getActiveOrders();
      }

      status.put("nodes", nodeStatuses);
      status.put("totalOrders", totalOrders);
      status.put("activeOrders", activeOrders);
      status.put("numberOfNodes", numberOfNodes);
      status.put("etaAccuracy", etaPredictor.getAverageETAAccuracy());

      return status;
   }

   public void triggerBullyElection() throws RemoteException {
      for (NodeService node : nodes) {
         node.setLeader(false);
      }
      nodes.get(0).startBullyElection();
   }

   public void triggerRingElection() throws RemoteException {
      for (NodeService node : nodes) {
         node.setLeader(false);
      }
      nodes.get(0).startRingElection(0);
   }

   public void tickAllClocks() throws RemoteException {
      for (NodeService node : nodes) {
         ((NodeServiceImpl) node).incrementClock();
      }
      System.out.println("All Lamport clocks incremented");
   }

   public void simulateNodeFailure(int nodeId) throws RemoteException {
      NodeService node = getNodeById(nodeId);
      if (node != null && node.isLeader()) {
         System.out.println("Simulating leader failure: Node " + nodeId);
         node.setLeader(false);
         // Trigger election
         triggerBullyElection();
      }
   }

   public ETAPredictor getEtaPredictor() {
      return etaPredictor;
   }

   public void shutdown() {
      scheduler.shutdown();
      for (NodeService node : nodes) {
         if (node instanceof NodeServiceImpl) {
            ((NodeServiceImpl) node).shutdown();
         }
      }
   }
}