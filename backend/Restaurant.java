package backend;

public class Restaurant {
   private String name;
   private String cuisine;
   private double rating;
   private String deliveryTime;

   public Restaurant(String name, String cuisine, double rating, String deliveryTime) {
      this.name = name;
      this.cuisine = cuisine;
      this.rating = rating;
      this.deliveryTime = deliveryTime;
   }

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
}