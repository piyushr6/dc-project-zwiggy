package backend;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

public interface NodeService extends Remote {
   // Order operations
   void replicateOrder(Order order, int senderClock) throws RemoteException;

   List<Order> getOrders() throws RemoteException;

   // Node information
   int getNodeId() throws RemoteException;

   boolean isLeader() throws RemoteException;

   void setLeader(boolean isLeader) throws RemoteException;

   int getLamportClock() throws RemoteException;

   void updateLamportClock(int receivedClock) throws RemoteException;

   int getLoad() throws RemoteException;

   // Election operations
   void startBullyElection() throws RemoteException;

   void receiveBullyMessage(String messageType, int senderId) throws RemoteException;

   void startRingElection(int initiatorId) throws RemoteException;

   void receiveRingMessage(int candidateId, boolean isElectionMessage) throws RemoteException;

   // Health check
   boolean ping() throws RemoteException;
}