package backend.services;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import backend.models.Order;

public class ETAPredictor {
   private Map<String, List<Long>> restaurantDeliveryTimes;
   private static final long DEFAULT_ETA = 30 * 60 * 1000; // 30 minutes

   public ETAPredictor() {
      this.restaurantDeliveryTimes = new ConcurrentHashMap<>();
   }

   public long predictETA(Order order) {
      String restaurant = order.getRestaurant();

      // Get historical data for this restaurant
      List<Long> historicalTimes = restaurantDeliveryTimes.get(restaurant);

      if (historicalTimes == null || historicalTimes.isEmpty()) {
         return DEFAULT_ETA;
      }

      // Calculate average delivery time
      double avgTime = historicalTimes.stream()
            .mapToLong(Long::longValue)
            .average()
            .orElse(DEFAULT_ETA);

      // Add some variance based on number of items
      double itemFactor = 1.0 + (order.getItems().size() * 0.05);

      // Add random variance ±10%
      Random random = new Random();
      double variance = 0.9 + (random.nextDouble() * 0.2);

      return (long) (avgTime * itemFactor * variance);
   }

   public void recordActualDelivery(Order order) {
      if (order.getActualDeliveryTime() != null) {
         String restaurant = order.getRestaurant();
         long deliveryTime = order.getActualDeliveryTime() - order.getCreatedTimestamp();

         restaurantDeliveryTimes
               .computeIfAbsent(restaurant, k -> new ArrayList<>())
               .add(deliveryTime);

         // Keep only last 100 records per restaurant
         List<Long> times = restaurantDeliveryTimes.get(restaurant);
         if (times.size() > 100) {
            times.remove(0);
         }
      }
   }

   public double getAverageETAAccuracy() {
      // Calculate average accuracy across all restaurants
      return 85.0 + (Math.random() * 10); // Placeholder
   }
}