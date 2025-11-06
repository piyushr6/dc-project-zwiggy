package backend.models;

import java.io.Serializable;

public class NodeMetrics implements Serializable {
   private static final long serialVersionUID = 1L;

   private int nodeId;
   private long currentLoad;
   private long totalOrders;
   private long activeOrders;
   private long ordersReceived;
   private long ordersProcessed;
   private double avgProcessingTime;
   private long uptime;
   private long startTime;

   public NodeMetrics(int nodeId) {
      this.nodeId = nodeId;
      this.startTime = System.currentTimeMillis();
      this.currentLoad = 0;
      this.totalOrders = 0;
      this.activeOrders = 0;
      this.ordersReceived = 0;
      this.ordersProcessed = 0;
      this.avgProcessingTime = 0;
   }

   public void incrementOrdersReceived() {
      ordersReceived++;
   }

   public void incrementOrdersProcessed() {
      ordersProcessed++;
   }

   public long getUptime() {
      return System.currentTimeMillis() - startTime;
   }

   // Getters and Setters
   public int getNodeId() {
      return nodeId;
   }

   public long getCurrentLoad() {
      return currentLoad;
   }

   public void setCurrentLoad(long load) {
      this.currentLoad = load;
   }

   public long getTotalOrders() {
      return totalOrders;
   }

   public void setTotalOrders(long total) {
      this.totalOrders = total;
   }

   public long getActiveOrders() {
      return activeOrders;
   }

   public void setActiveOrders(long active) {
      this.activeOrders = active;
   }

   public long getOrdersReceived() {
      return ordersReceived;
   }

   public long getOrdersProcessed() {
      return ordersProcessed;
   }

   public double getAvgProcessingTime() {
      return avgProcessingTime;
   }

   public void setAvgProcessingTime(double avg) {
      this.avgProcessingTime = avg;
   }
}