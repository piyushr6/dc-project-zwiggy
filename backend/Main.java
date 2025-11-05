package backend;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

public class Main {
   public static void main(String[] args) {
      try {
         System.out.println("=== Distributed Food Delivery Platform ===");
         System.out.println("Starting RMI Registry on port 1099...");

         // Start RMI Registry
         Registry registry = LocateRegistry.createRegistry(1099);
         System.out.println("✓ RMI Registry started");

         // Initialize the distributed system
         System.out.println("\nInitializing distributed nodes...");
         DistributedSystem system = new DistributedSystem(4); // 4 nodes
         system.initialize();
         System.out.println("✓ 4 nodes initialized");

         // Start REST API Gateway
         System.out.println("\nStarting REST API Gateway on port 8080...");
         RestGateway gateway = new RestGateway(system, 8080);
         gateway.start();
         System.out.println("✓ REST API Gateway started");

         System.out.println("\n=== System Ready ===");
         System.out.println("REST API: http://localhost:8080");
         System.out.println("Frontend: http://localhost:5173");
         System.out.println("\nPress Ctrl+C to stop...\n");

         // Keep running
         Thread.currentThread().join();

      } catch (Exception e) {
         System.err.println("System startup failed: " + e.getMessage());
         e.printStackTrace();
      }
   }
}