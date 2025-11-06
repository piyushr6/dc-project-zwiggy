package backend.api;

import java.util.stream.Collectors;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;

import org.json.JSONArray;
import org.json.JSONObject;

import backend.api.RestGateway.BatchOrderHandler;
import backend.api.RestGateway.BullyElectionHandler;
import backend.api.RestGateway.ClockTickHandler;
import backend.api.RestGateway.NodeFailureHandler;
import backend.api.RestGateway.NodesHandler;
import backend.api.RestGateway.OrderHandler;
import backend.api.RestGateway.OrdersHandler;
import backend.api.RestGateway.RestaurantsHandler;
import backend.api.RestGateway.RingElectionHandler;
import backend.api.RestGateway.SystemStatusHandler;
import backend.models.*;
import backend.services.*;
import backend.system.DistributedSystem;
import backend.models.Order;

/**
 * RestGateway — Lightweight HTTP REST layer exposing distributed system data.
 * 
 * Provides:
 * - /restaurants
 * - /order (POST)
 * - /orders (GET)
 * - /orders/batch (POST)
 * - /nodes
 * - /system/status
 * - /election/bully, /election/ring
 * - /clock/tick
 * - /node/fail
 */
public class RestGateway {

   private final DistributedSystem system;
   private final HttpServer server;

   public RestGateway(DistributedSystem system, int port) throws IOException {
      this.system = system;
      this.server = HttpServer.create(new InetSocketAddress(port), 0);
      setupEndpoints();
   }

   private void setupEndpoints() {
      server.createContext("/restaurants", new RestaurantsHandler());
      server.createContext("/order", new OrderHandler());
      server.createContext("/orders", new OrdersHandler());
      server.createContext("/orders/batch", new BatchOrderHandler());
      server.createContext("/nodes", new NodesHandler());
      server.createContext("/system/status", new SystemStatusHandler());
      server.createContext("/election/bully", new BullyElectionHandler());
      server.createContext("/election/ring", new RingElectionHandler());
      server.createContext("/clock/tick", new ClockTickHandler());
      server.createContext("/node/fail", new NodeFailureHandler());
   }

   public void start() {
      server.setExecutor(null);
      server.start();
      System.out.println("✅ REST API running on port " + server.getAddress().getPort());
   }

   /* ====================== UTILITIES ====================== */

   private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
      exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
      exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
      exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
      exchange.getResponseHeaders().add("Content-Type", "application/json");

      byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(statusCode, bytes.length);
      try (OutputStream os = exchange.getResponseBody()) {
         os.write(bytes);
      }
   }

   private String readRequestBody(HttpExchange exchange) throws IOException {
      return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
   }

   private JSONObject orderToJson(Order order) {
      JSONObject json = new JSONObject();
      json.put("orderId", order.getOrderId());
      json.put("customerId", order.getCustomerId());
      json.put("restaurant", order.getRestaurant());
      json.put("items", new JSONArray(order.getItems()));
      json.put("state", order.getState().name());
      json.put("stateDisplay", order.getState().getDisplayName());
      json.put("progress", order.getState().getProgressPercentage());
      json.put("assignedNodeId", order.getAssignedNodeId());
      json.put("createdByNodeId", order.getCreatedByNodeId());
      json.put("createdTimestamp", order.getCreatedTimestamp());
      json.put("lastUpdatedTimestamp", order.getLastUpdatedTimestamp());
      json.put("lamportClock", order.getLamportClock());
      json.put("totalAmount", order.getTotalAmount());
      json.put("deliveryAddress", order.getDeliveryAddress());

      if (order.getEstimatedDeliveryTime() != null) {
         json.put("estimatedDeliveryTime", order.getEstimatedDeliveryTime());
         json.put("remainingTime", order.getRemainingTime());
      }
      if (order.getActualDeliveryTime() != null) {
         json.put("actualDeliveryTime", order.getActualDeliveryTime());
         json.put("deliveryAccuracy", order.getDeliveryAccuracy());
      }

      JSONArray history = new JSONArray();
      for (Order.StateTransition st : order.getStateHistory()) {
         JSONObject stJson = new JSONObject();
         stJson.put("state", st.getState().name());
         stJson.put("nodeId", st.getNodeId());
         stJson.put("timestamp", st.getTimestamp());
         stJson.put("lamportClock", st.getLamportClock());
         history.put(stJson);
      }
      json.put("stateHistory", history);

      return json;
   }

   /* ====================== HANDLERS ====================== */

   /** GET /restaurants */
   class RestaurantsHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         JSONArray json = new JSONArray();
         for (Restaurant r : system.getRestaurants()) {
            JSONObject obj = new JSONObject();
            obj.put("name", r.getName());
            obj.put("cuisine", r.getCuisine());
            obj.put("rating", r.getRating());
            obj.put("deliveryTime", r.getDeliveryTime());
            obj.put("avgPreparationTime", r.getAvgPreparationTime());
            obj.put("isOpen", r.isOpen());
            obj.put("currentOrders", r.getCurrentOrders());
            json.put(obj);
         }

         sendResponse(exchange, 200, json.toString());
      }
   }

   /** POST /order */
   class OrderHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            String body = readRequestBody(exchange);
            JSONObject json = new JSONObject(body);

            String customerId = json.optString("customerId", "CUST-" + UUID.randomUUID().toString().substring(0, 8));
            String restaurant = json.getString("restaurant");
            JSONArray itemsArray = json.getJSONArray("items");
            String address = json.getString("address");
            double amount = json.getDouble("amount");

            List<String> items = new ArrayList<>();
            for (int i = 0; i < itemsArray.length(); i++) {
               items.add(itemsArray.getString(i));
            }

            String orderId = system.placeOrder(customerId, restaurant, items, address, amount);

            JSONObject response = new JSONObject();
            response.put("orderId", orderId);
            response.put("status", "success");
            response.put("message", "Order placed successfully");

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   /** GET /orders or GET /orders/{id} */
   class OrdersHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getQuery();

            // GET /orders/{id}
            if (path.matches(".*/orders/[A-Za-z0-9_-]+$") && !path.endsWith("/orders")) {
               String orderId = path.substring(path.lastIndexOf("/") + 1);
               Order order = system.getOrderById(orderId);

               if (order != null) {
                  sendResponse(exchange, 200, orderToJson(order).toString());
               } else {
                  sendResponse(exchange, 404, "{\"error\":\"Order not found\"}");
               }
               return;
            }

            // GET /orders
            List<Order> orders = system.getAllOrders();

            if (query != null && query.contains("state=")) {
               String stateParam = query.split("state=")[1].split("&")[0];
               OrderState filterState = OrderState.valueOf(stateParam.toUpperCase());
               orders = orders.stream()
                     .filter(o -> o.getState() == filterState)
                     .collect(Collectors.toList());
            }

            JSONArray jsonArray = new JSONArray();
            for (Order order : orders) {
               jsonArray.put(orderToJson(order));
            }

            sendResponse(exchange, 200, jsonArray.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   /** POST /orders/batch */
   class BatchOrderHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            String body = readRequestBody(exchange);
            JSONObject json = new JSONObject(body);
            JSONArray ordersArray = json.getJSONArray("orders");

            List<Map<String, Object>> orderRequests = new ArrayList<>();

            for (int i = 0; i < ordersArray.length(); i++) {
               JSONObject orderJson = ordersArray.getJSONObject(i);
               Map<String, Object> orderMap = new HashMap<>();

               orderMap.put("customerId", orderJson.optString("customerId",
                     "CUST-" + UUID.randomUUID().toString().substring(0, 8)));
               orderMap.put("restaurant", orderJson.getString("restaurant"));

               JSONArray itemsArray = orderJson.getJSONArray("items");
               List<String> items = new ArrayList<>();
               for (int j = 0; j < itemsArray.length(); j++) {
                  items.add(itemsArray.getString(j));
               }
               orderMap.put("items", items);
               orderMap.put("address", orderJson.getString("address"));
               orderMap.put("amount", orderJson.getDouble("amount"));

               orderRequests.add(orderMap);
            }

            OrderBatch batch = system.placeBatchOrders(orderRequests);

            JSONObject response = new JSONObject();
            response.put("batchId", batch.getBatchId());
            response.put("totalOrders", batch.getTotalOrders());
            response.put("successfulOrders", batch.getSuccessfulOrders());
            response.put("failedOrders", batch.getFailedOrders());
            response.put("timestamp", batch.getTimestamp());

            JSONArray orderIds = new JSONArray();
            for (Order order : batch.getOrders()) {
               orderIds.put(order.getOrderId());
            }
            response.put("orderIds", orderIds);

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   /** GET /nodes */
   class NodesHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         try {
            JSONArray json = new JSONArray();
            for (NodeService node : system.getNodes()) {
               JSONObject obj = new JSONObject();
               NodeMetrics metrics = node.getMetrics();

               obj.put("nodeId", node.getNodeId());
               obj.put("isLeader", node.isLeader());
               obj.put("lamportClock", node.getLamportClock());
               obj.put("load", node.getLoad());
               obj.put("totalOrders", metrics.getTotalOrders());
               obj.put("activeOrders", metrics.getActiveOrders());
               obj.put("ordersReceived", metrics.getOrdersReceived());
               obj.put("ordersProcessed", metrics.getOrdersProcessed());
               obj.put("uptime", metrics.getUptime());

               json.put(obj);
            }

            sendResponse(exchange, 200, json.toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }

   /** GET /system/status */
   class SystemStatusHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         try {
            Map<String, Object> status = system.getSystemStatus();
            sendResponse(exchange, 200, new JSONObject(status).toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }

   /** POST /election/bully */
   class BullyElectionHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.triggerBullyElection();
            Thread.sleep(1000);

            NodeService leader = system.getLeader();
            JSONObject response = new JSONObject();
            response.put("algorithm", "bully");
            response.put("newLeader", leader != null ? leader.getNodeId() : -1);
            response.put("status", "success");

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }

   /** POST /election/ring */
   class RingElectionHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.triggerRingElection();
            Thread.sleep(1000);

            NodeService leader = system.getLeader();
            JSONObject response = new JSONObject();
            response.put("algorithm", "ring");
            response.put("newLeader", leader != null ? leader.getNodeId() : -1);
            response.put("status", "success");

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }

   /** POST /clock/tick */
   class ClockTickHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.tickAllClocks();

            JSONObject response = new JSONObject();
            response.put("status", "success");
            response.put("message", "All clocks incremented");

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }

   /** POST /node/fail */
   class NodeFailureHandler implements HttpHandler {
      @Override
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            String body = readRequestBody(exchange);
            JSONObject json = new JSONObject(body);
            int nodeId = json.getInt("nodeId");

            system.simulateNodeFailure(nodeId);

            JSONObject response = new JSONObject();
            response.put("status", "success");
            response.put("message", "Node failure simulated");
            response.put("failedNodeId", nodeId);

            sendResponse(exchange, 200, response.toString());
         } catch (Exception e) {
            sendResponse(exchange, 500, "{\"error\":\"" + e.getMessage() + "\"}");
         }
      }
   }
}
