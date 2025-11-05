package backend;

import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class NodeServiceImpl extends UnicastRemoteObject implements NodeService {
   private int nodeId;
   private boolean isLeader;
   private int lamportClock;
   private List<Order> orders;
   private DistributedSystem system;
   private int load;

   public NodeServiceImpl(int nodeId, DistributedSystem system) throws RemoteException {
      super();
      this.nodeId = nodeId;
      this.isLeader = false;
      this.lamportClock = 0;
      this.orders = new CopyOnWriteArrayList<>();
      this.system = system;
      this.load = 0;
   }

   @Override
   public synchronized void replicateOrder(Order order, int senderClock) throws RemoteException {
      // Update Lamport clock
      lamportClock = Math.max(lamportClock, senderClock) + 1;

      // Add order if not already present
      boolean exists = orders.stream().anyMatch(o -> o.getOrderId().equals(order.getOrderId()));
      if (!exists) {
         orders.add(order);
         load++;
         System.out.println("Node " + nodeId + " replicated order: " + order.getOrderId() +
               " [Clock: " + lamportClock + "]");
      }
   }

   @Override
   public List<Order> getOrders() throws RemoteException {
      return new ArrayList<>(orders);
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
      return load;
   }

   // Bully Algorithm Implementation
   @Override
   public void startBullyElection() throws RemoteException {
      System.out.println("Node " + nodeId + " starting Bully election");
      lamportClock++;

      boolean receivedResponse = false;

      // Send ELECTION message to all higher-ID nodes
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

      // If no higher nodes responded, become leader
      if (!receivedResponse) {
         setLeader(true);
         announceVictory();
      }
   }

   @Override
   public void receiveBullyMessage(String messageType, int senderId) throws RemoteException {
      lamportClock++;

      if (messageType.equals("ELECTION")) {
         System.out.println("Node " + nodeId + " received ELECTION from Node " + senderId);
         // Send OK response and start own election
         try {
            system.getNodeById(senderId).receiveBullyMessage("OK", nodeId);
         } catch (Exception e) {
            // Sender might be down
         }
         startBullyElection();
      } else if (messageType.equals("COORDINATOR")) {
         System.out.println("Node " + nodeId + " received COORDINATOR from Node " + senderId);
         setLeader(false);
      }
   }

   private void announceVictory() throws RemoteException {
      System.out.println("Node " + nodeId + " announcing COORDINATOR");
      for (NodeService node : system.getNodes()) {
         try {
            if (node.getNodeId() != nodeId) {
               node.receiveBullyMessage("COORDINATOR", nodeId);
            }
         } catch (Exception e) {
            // Node might be down
         }
      }
   }

   // Ring Algorithm Implementation
   @Override
   public void startRingElection(int initiatorId) throws RemoteException {
      System.out.println("Node " + nodeId + " starting Ring election (initiator: " + initiatorId + ")");
      lamportClock++;

      // Send election message with this node's ID to next node
      NodeService nextNode = system.getNextNode(nodeId);
      if (nextNode != null) {
         nextNode.receiveRingMessage(nodeId, true);
      }
   }

   @Override
   public void receiveRingMessage(int candidateId, boolean isElectionMessage) throws RemoteException {
      lamportClock++;

      if (isElectionMessage) {
         System.out.println("Node " + nodeId + " received Ring ELECTION with candidate " + candidateId);

         int maxId = Math.max(nodeId, candidateId);

         // Forward to next node
         NodeService nextNode = system.getNextNode(nodeId);
         if (nextNode != null) {
            if (nextNode.getNodeId() == candidateId) {
               // Message completed the ring, announce coordinator
               nextNode.receiveRingMessage(maxId, false);
            } else {
               nextNode.receiveRingMessage(maxId, true);
            }
         }
      } else {
         // This is the coordinator announcement
         System.out.println("Node " + nodeId + " received Ring COORDINATOR: Node " + candidateId);
         setLeader(nodeId == candidateId);

         // Forward coordinator message
         NodeService nextNode = system.getNextNode(nodeId);
         if (nextNode != null && nextNode.getNodeId() != candidateId) {
            nextNode.receiveRingMessage(candidateId, false);
         }
      }
   }

   @Override
   public boolean ping() throws RemoteException {
      return true;
   }

   public synchronized void incrementClock() {
      lamportClock++;
   }
}