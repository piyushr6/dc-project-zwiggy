package backend;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import org.json.JSONArray;
import org.json.JSONObject;

public class RestGateway {
   private DistributedSystem system;
   private HttpServer server;

   public RestGateway(DistributedSystem system, int port) throws IOException {
      this.system = system;
      this.server = HttpServer.create(new InetSocketAddress(port), 0);
      setupEndpoints();
   }

   private void setupEndpoints() {
      server.createContext("/restaurants", new RestaurantsHandler());
      server.createContext("/order", new OrderHandler());
      server.createContext("/nodes", new NodesHandler());
      server.createContext("/election/bully", new BullyElectionHandler());
      server.createContext("/election/ring", new RingElectionHandler());
      server.createContext("/clock/tick", new ClockTickHandler());
   }

   public void start() {
      server.setExecutor(null);
      server.start();
   }

   private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
      // Add CORS headers
      exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
      exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
      exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
      exchange.getResponseHeaders().add("Content-Type", "application/json");

      byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(statusCode, bytes.length);
      OutputStream os = exchange.getResponseBody();
      os.write(bytes);
      os.close();
   }

   private String readRequestBody(HttpExchange exchange) throws IOException {
      return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
   }

   class RestaurantsHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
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
            json.put(obj);
         }

         sendResponse(exchange, 200, json.toString());
      }
   }

   class OrderHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            String body = readRequestBody(exchange);
            JSONObject json = new JSONObject(body);

            String restaurant = json.getString("restaurant");
            JSONArray itemsArray = json.getJSONArray("items");
            List<String> items = new java.util.ArrayList<>();
            for (int i = 0; i < itemsArray.length(); i++) {
               items.add(itemsArray.getString(i));
            }

            String orderId = system.placeOrder(restaurant, items);

            JSONObject response = new JSONObject();
            response.put("orderId", orderId);
            response.put("status", "success");

            sendResponse(exchange, 200, response.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   class NodesHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         try {
            JSONArray json = new JSONArray();
            for (NodeService node : system.getNodes()) {
               JSONObject obj = new JSONObject();
               obj.put("nodeId", node.getNodeId());
               obj.put("isLeader", node.isLeader());
               obj.put("lamportClock", node.getLamportClock());
               obj.put("orderCount", node.getOrders().size());
               obj.put("load", node.getLoad());
               json.put(obj);
            }

            sendResponse(exchange, 200, json.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   class BullyElectionHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.triggerBullyElection();

            // Wait a bit for election to complete
            Thread.sleep(1000);

            NodeService leader = system.getLeader();
            JSONObject response = new JSONObject();
            response.put("algorithm", "bully");
            response.put("newLeader", leader != null ? leader.getNodeId() : -1);

            sendResponse(exchange, 200, response.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   class RingElectionHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.triggerRingElection();

            // Wait a bit for election to complete
            Thread.sleep(1000);

            NodeService leader = system.getLeader();
            JSONObject response = new JSONObject();
            response.put("algorithm", "ring");
            response.put("newLeader", leader != null ? leader.getNodeId() : -1);

            sendResponse(exchange, 200, response.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }

   class ClockTickHandler implements HttpHandler {
      public void handle(HttpExchange exchange) throws IOException {
         if ("OPTIONS".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 200, "");
            return;
         }

         if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
            return;
         }

         try {
            system.tickAllClocks();

            JSONObject response = new JSONObject();
            response.put("status", "success");

            sendResponse(exchange, 200, response.toString());

         } catch (Exception e) {
            JSONObject error = new JSONObject();
            error.put("error", e.getMessage());
            sendResponse(exchange, 500, error.toString());
         }
      }
   }
}







