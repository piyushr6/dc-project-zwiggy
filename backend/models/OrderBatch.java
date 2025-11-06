package backend.models;

import java.util.ArrayList;
import java.util.List;

public class OrderBatch {
   private String batchId;
   private List<Order> orders;
   private long timestamp;
   private int totalOrders;
   private int successfulOrders;
   private int failedOrders;

   public OrderBatch(String batchId) {
      this.batchId = batchId;
      this.orders = new ArrayList<>();
      this.timestamp = System.currentTimeMillis();
      this.totalOrders = 0;
      this.successfulOrders = 0;
      this.failedOrders = 0;
   }

   public void addOrder(Order order) {
      orders.add(order);
      totalOrders++;
      successfulOrders++;
   }

   public void recordFailure() {
      totalOrders++;
      failedOrders++;
   }

   // Getters
   public String getBatchId() {
      return batchId;
   }

   public List<Order> getOrders() {
      return orders;
   }

   public long getTimestamp() {
      return timestamp;
   }

   public int getTotalOrders() {
      return totalOrders;
   }

   public int getSuccessfulOrders() {
      return successfulOrders;
   }

   public int getFailedOrders() {
      return failedOrders;
   }
}