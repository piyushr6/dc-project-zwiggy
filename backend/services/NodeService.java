package backend.services;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;

import backend.models.Order;
import backend.models.OrderState;
import backend.models.NodeMetrics;

public interface NodeService extends Remote {
   // Order operations
   void replicateOrder(Order order, int senderClock) throws RemoteException;

   void updateOrderState(String orderId, OrderState newState, int senderClock) throws RemoteException;

   void syncOrders(List<Order> orders, int senderClock) throws RemoteException;

   List<Order> getOrders() throws RemoteException;

   Order getOrderById(String orderId) throws RemoteException;

   List<Order> getActiveOrders() throws RemoteException;

   // Node information
   int getNodeId() throws RemoteException;

   boolean isLeader() throws RemoteException;

   void setLeader(boolean isLeader) throws RemoteException;

   int getLamportClock() throws RemoteException;

   void updateLamportClock(int receivedClock) throws RemoteException;

   int getLoad() throws RemoteException;

   NodeMetrics getMetrics() throws RemoteException;

   // Election operations
   void startBullyElection() throws RemoteException;

   void receiveBullyMessage(String messageType, int senderId) throws RemoteException;

   void startRingElection(int initiatorId) throws RemoteException;

   void receiveRingMessage(int candidateId, boolean isElectionMessage) throws RemoteException;

   // State management
   void processNextState(String orderId) throws RemoteException;

   void broadcastStateChange(String orderId, OrderState newState, int clock) throws RemoteException;

   // Recovery operations
   void recoverFromFailure() throws RemoteException;

   Map<String, Order> getOrderMap() throws RemoteException;

   // Health check
   boolean ping() throws RemoteException;
}