package backend.models;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Order implements Serializable {
   private static final long serialVersionUID = 1L;

   private String orderId;
   private String customerId;
   private String restaurant;
   private List<String> items;
   private OrderState state;
   private int assignedNodeId;
   private int createdByNodeId;
   private long createdTimestamp;
   private long lastUpdatedTimestamp;
   private int lamportClock;
   private double totalAmount;
   private String deliveryAddress;
   private List<StateTransition> stateHistory;
   private Long estimatedDeliveryTime; // in milliseconds
   private Long actualDeliveryTime;

   public Order(String customerId, String restaurant, List<String> items,
         String deliveryAddress, double totalAmount, int nodeId) {
      this.orderId = "ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
      this.customerId = customerId;
      this.restaurant = restaurant;
      this.items = new ArrayList<>(items);
      this.state = OrderState.RECEIVED;
      this.assignedNodeId = nodeId;
      this.createdByNodeId = nodeId;
      this.createdTimestamp = System.currentTimeMillis();
      this.lastUpdatedTimestamp = createdTimestamp;
      this.lamportClock = 0;
      this.totalAmount = totalAmount;
      this.deliveryAddress = deliveryAddress;
      this.stateHistory = new ArrayList<>();
      addStateTransition(OrderState.RECEIVED, nodeId, 0);
   }

   public synchronized void updateState(OrderState newState, int nodeId, int clock) {
      if (this.state != newState && !this.state.isFinal()) {
         this.state = newState;
         this.lastUpdatedTimestamp = System.currentTimeMillis();
         this.lamportClock = clock;
         addStateTransition(newState, nodeId, clock);

         if (newState == OrderState.DELIVERED && actualDeliveryTime == null) {
            actualDeliveryTime = System.currentTimeMillis();
         }
      }
   }

   private void addStateTransition(OrderState state, int nodeId, int clock) {
      stateHistory.add(new StateTransition(state, nodeId, System.currentTimeMillis(), clock));
   }

   public void setEstimatedDeliveryTime(long eta) {
      this.estimatedDeliveryTime = eta;
   }

   public long getRemainingTime() {
      if (state == OrderState.DELIVERED || estimatedDeliveryTime == null) {
         return 0;
      }
      long remaining = estimatedDeliveryTime - (System.currentTimeMillis() - createdTimestamp);
      return Math.max(0, remaining);
   }

   public int getDeliveryAccuracy() {
      if (actualDeliveryTime == null || estimatedDeliveryTime == null) {
         return 0;
      }
      long actual = actualDeliveryTime - createdTimestamp;
      long diff = Math.abs(actual - estimatedDeliveryTime);
      return (int) (100 - (diff * 100.0 / estimatedDeliveryTime));
   }

   // ---------------- Getters ----------------
   public String getOrderId() {
      return orderId;
   }

   public String getCustomerId() {
      return customerId;
   }

   public String getRestaurant() {
      return restaurant;
   }

   public List<String> getItems() {
      return new ArrayList<>(items);
   }

   public OrderState getState() {
      return state;
   }

   public int getAssignedNodeId() {
      return assignedNodeId;
   }

   public int getCreatedByNodeId() {
      return createdByNodeId;
   }

   public long getCreatedTimestamp() {
      return createdTimestamp;
   }

   public long getLastUpdatedTimestamp() {
      return lastUpdatedTimestamp;
   }

   public int getLamportClock() {
      return lamportClock;
   }

   public double getTotalAmount() {
      return totalAmount;
   }

   public String getDeliveryAddress() {
      return deliveryAddress;
   }

   public List<StateTransition> getStateHistory() {
      return new ArrayList<>(stateHistory);
   }

   public Long getEstimatedDeliveryTime() {
      return estimatedDeliveryTime;
   }

   public Long getActualDeliveryTime() {
      return actualDeliveryTime;
   }

   public void setAssignedNodeId(int nodeId) {
      this.assignedNodeId = nodeId;
   }

   @Override
   public String toString() {
      return String.format("Order[%s, %s, %s, Node %d]",
            orderId, restaurant, state, assignedNodeId);
   }

   // ✅ Inner class for order state changes
   public static class StateTransition implements Serializable {
      private static final long serialVersionUID = 1L;

      private final OrderState state;
      private final int nodeId;
      private final long timestamp;
      private final int lamportClock;

      public StateTransition(OrderState state, int nodeId, long timestamp, int lamportClock) {
         this.state = state;
         this.nodeId = nodeId;
         this.timestamp = timestamp;
         this.lamportClock = lamportClock;
      }

      public OrderState getState() {
         return state;
      }

      public int getNodeId() {
         return nodeId;
      }

      public long getTimestamp() {
         return timestamp;
      }

      public int getLamportClock() {
         return lamportClock;
      }
   }
}
