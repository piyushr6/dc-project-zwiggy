package backend;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import backend.api.RestGateway;
import backend.system.DistributedSystem;

public class Main {
   public static void main(String[] args) {
      try {

         System.out.println("Distributed Food Delivery Platform - Enhanced v2.0");

         System.out.println();

         System.out.println(" Starting RMI Registry on port 1099...");
         Registry registry = LocateRegistry.createRegistry(1099);
         System.out.println("RMI Registry started successfully");
         System.out.println();

         System.out.println("Initializing distributed system with 4 nodes...");
         DistributedSystem system = new DistributedSystem(4);
         system.initialize();
         System.out.println("All nodes initialized and registered");
         System.out.println();

         System.out.println("Starting REST API Gateway on port 8080...");
         RestGateway gateway = new RestGateway(system, 8080);
         gateway.start();
         System.out.println("REST API Gateway started successfully");
         System.out.println();

         System.out.println("System Ready");

         System.out.println("REST API:  http://localhost:8080");
         System.out.println("Frontend:  http://localhost:5173");
         System.out.println("RMI Port:  1099");

         System.out.println("Features:");
         System.out.println(" - Batch Order Processing");
         System.out.println(" - Order Lifecycle Management");
         System.out.println(" - Leader Election (Bully & Ring)");
         System.out.println(" - Automatic State Synchronization");
         System.out.println(" - Load-Based Distribution");
         System.out.println(" - Failure Recovery");
         System.out.println(" - Lamport Clock Synchronization");
         System.out.println(" - Predictive ETA Calculation");

         System.out.println();
         System.out.println("System monitoring active...");
         System.out.println("Press Ctrl+C to shutdown");
         System.out.println();

         // Add shutdown hook
         Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down system...");
            system.shutdown();
            System.out.println("System shutdown complete");
         }));

         // Keep running
         Thread.currentThread().join();

      } catch (Exception e) {
         System.err.println("System startup failed: " + e.getMessage());
         e.printStackTrace();
         System.exit(1);
      }
   }
}