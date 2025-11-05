package backend;

import java.io.Serializable;
import java.util.List;

public class Order implements Serializable {
   private static final long serialVersionUID = 1L;

   private String orderId;
   private String restaurant;
   private List<String> items;
   private String status;
   private long timestamp;
   private int nodeId;

   public Order(String orderId, String restaurant, List<String> items, int nodeId) {
      this.orderId = orderId;
      this.restaurant = restaurant;
      this.items = items;
      this.status = "PENDING";
      this.timestamp = System.currentTimeMillis();
      this.nodeId = nodeId;
   }

   public String getOrderId() {
      return orderId;
   }

   public String getRestaurant() {
      return restaurant;
   }

   public List<String> getItems() {
      return items;
   }

   public String getStatus() {
      return status;
   }

   public long getTimestamp() {
      return timestamp;
   }

   public int getNodeId() {
      return nodeId;
   }

   public void setStatus(String status) {
      this.status = status;
   }
}
