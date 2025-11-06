package backend.models;

import java.io.Serializable;

public class Restaurant implements Serializable {
   private static final long serialVersionUID = 1L;

   private String name;
   private String cuisine;
   private double rating;
   private String deliveryTime;
   private int avgPreparationTime; // in minutes
   private boolean isOpen;
   private int currentOrders;

   public Restaurant(String name, String cuisine, double rating,
         String deliveryTime, int avgPreparationTime) {
      this.name = name;
      this.cuisine = cuisine;
      this.rating = rating;
      this.deliveryTime = deliveryTime;
      this.avgPreparationTime = avgPreparationTime;
      this.isOpen = true;
      this.currentOrders = 0;
   }

   public void incrementOrders() {
      currentOrders++;
   }

   public void decrementOrders() {
      if (currentOrders > 0) {
         currentOrders--;
      }
   }

   // Getters and Setters
   public String getName() {
      return name;
   }

   public String getCuisine() {
      return cuisine;
   }

   public double getRating() {
      return rating;
   }

   public String getDeliveryTime() {
      return deliveryTime;
   }

   public int getAvgPreparationTime() {
      return avgPreparationTime;
   }

   public boolean isOpen() {
      return isOpen;
   }

   public void setOpen(boolean open) {
      this.isOpen = open;
   }

   public int getCurrentOrders() {
      return currentOrders;
   }
}