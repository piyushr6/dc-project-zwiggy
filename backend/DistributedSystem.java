package backend;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DistributedSystem {
   private List<NodeService> nodes;
   private int numberOfNodes;
   private int currentNodeIndex;
   private List<Restaurant> restaurants;

   public DistributedSystem(int numberOfNodes) {
      this.numberOfNodes = numberOfNodes;
      this.nodes = new ArrayList<>();
      this.currentNodeIndex = 0;
      initializeRestaurants();
   }

   public void initialize() throws Exception {
      Registry registry = LocateRegistry.getRegistry(1099);

      // Create and register nodes
      for (int i = 0; i < numberOfNodes; i++) {
         NodeServiceImpl node = new NodeServiceImpl(i, this);
         nodes.add(node);
         registry.rebind("FoodNode" + i, node);
         System.out.println("  ✓ Node " + i + " registered");
      }

      // Elect initial leader (highest ID using Bully)
      nodes.get(numberOfNodes - 1).setLeader(true);
      System.out.println("  ✓ Initial leader: Node " + (numberOfNodes - 1));
   }

   private void initializeRestaurants() {
      restaurants = new ArrayList<>();
      restaurants.add(new Restaurant("Pizza Palace", "Italian", 4.5, "30-40 min"));
      restaurants.add(new Restaurant("Burger Hub", "American", 4.2, "20-30 min"));
      restaurants.add(new Restaurant("Sushi Express", "Japanese", 4.7, "40-50 min"));
      restaurants.add(new Restaurant("Curry House", "Indian", 4.4, "35-45 min"));
      restaurants.add(new Restaurant("Taco Fiesta", "Mexican", 4.3, "25-35 min"));
      restaurants.add(new Restaurant("Dragon Wok", "Chinese", 4.6, "30-40 min"));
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

   public NodeService getNodeRoundRobin() {
      NodeService node = nodes.get(currentNodeIndex);
      currentNodeIndex = (currentNodeIndex + 1) % nodes.size();
      return node;
   }

   public String placeOrder(String restaurant, List<String> items) throws RemoteException {
      NodeService leader = getLeader();
      if (leader == null) {
         throw new RemoteException("No leader available");
      }

      String orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8);
      Order order = new Order(orderId, restaurant, items, leader.getNodeId());

      int leaderClock = leader.getLamportClock() + 1;
      leader.updateLamportClock(leaderClock);
      leader.replicateOrder(order, leaderClock);

      System.out.println("Leader (Node " + leader.getNodeId() + ") received order: " + orderId);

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

      return orderId;
   }

   public void triggerBullyElection() throws RemoteException {
      // Reset all leaders
      for (NodeService node : nodes) {
         node.setLeader(false);
      }

      // Start election from node 0
      nodes.get(0).startBullyElection();
   }

   public void triggerRingElection() throws RemoteException {
      // Reset all leaders
      for (NodeService node : nodes) {
         node.setLeader(false);
      }

      // Start election from node 0
      nodes.get(0).startRingElection(0);
   }

   public void tickAllClocks() throws RemoteException {
      for (NodeService node : nodes) {
         ((NodeServiceImpl) node).incrementClock();
      }
      System.out.println("All Lamport clocks incremented");
   }
}