import React, { useState, useEffect } from 'react';
import {
   RefreshCw,
   Server,
   Clock,
   ShoppingCart,
   Users,
   Zap,
   TrendingUp,
   Package,
   AlertCircle,
   CheckCircle,
   Truck,
   ChefHat
} from 'lucide-react';

const API_BASE = 'http://localhost:8080';

const OrderStateColors = {
   RECEIVED: 'bg-blue-500',
   PREPARING: 'bg-yellow-500',
   OUT_FOR_DELIVERY: 'bg-orange-500',
   DELIVERED: 'bg-green-500',
   CANCELLED: 'bg-red-500'
};

const OrderStateIcons = {
   RECEIVED: Package,
   PREPARING: ChefHat,
   OUT_FOR_DELIVERY: Truck,
   DELIVERED: CheckCircle,
   CANCELLED: AlertCircle
};

const OrderStateDisplay = {
   RECEIVED: 'Order Received',
   PREPARING: 'Your order is being prepared',
   OUT_FOR_DELIVERY: 'Out for delivery',
   DELIVERED: 'Delivered',
   CANCELLED: 'Cancelled'
};

export default function EnhancedFoodDeliveryPlatform() {
   const [nodes, setNodes] = useState([]);
   const [restaurants, setRestaurants] = useState([]);
   const [orders, setOrders] = useState([]);
   const [systemStatus, setSystemStatus] = useState({});
   const [selectedRestaurant, setSelectedRestaurant] = useState('');
   const [items, setItems] = useState('');
   const [address, setAddress] = useState('123 Main St');
   const [amount, setAmount] = useState(100);
   const [customerId, setCustomerId] = useState('');
   const [loading, setLoading] = useState(false);
   const [message, setMessage] = useState(null);
   const [activeTab, setActiveTab] = useState('place');
   const [batchSize, setBatchSize] = useState(5);

   useEffect(() => {
      fetchData();
      const interval = setInterval(fetchData, 2000);
      return () => clearInterval(interval);
      // eslint-disable-next-line react-hooks/exhaustive-deps
   }, []);

   const fetchData = async () => {
      try {
         const [nodesRes, restaurantsRes, ordersRes, statusRes] = await Promise.all([
            fetch(`${API_BASE}/nodes`),
            fetch(`${API_BASE}/restaurants`),
            fetch(`${API_BASE}/orders`),
            fetch(`${API_BASE}/system/status`)
         ]);

         if (nodesRes.ok) setNodes(await nodesRes.json());
         if (restaurantsRes.ok) setRestaurants(await restaurantsRes.json());
         if (ordersRes.ok) {
            const allOrders = await ordersRes.json();
            setOrders(allOrders.sort((a, b) => (b.createdTimestamp || 0) - (a.createdTimestamp || 0)));
         }
         if (statusRes.ok) setSystemStatus(await statusRes.json());
      } catch (err) {
         console.error('Fetch error:', err);
         showMessage('Unable to fetch data from API', 'error');
      }
   };

   const placeOrder = async () => {
      if (!selectedRestaurant || !items || !address) {
         showMessage('Please fill all required fields', 'error');
         return;
      }

      setLoading(true);
      try {
         const res = await fetch(`${API_BASE}/order`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
               customerId: customerId || undefined,
               restaurant: selectedRestaurant,
               items: items.split(',').map(i => i.trim()),
               address: address,
               amount: parseFloat(amount)
            })
         });

         if (res.ok) {
            const data = await res.json();
            showMessage(`Your order has been placed successfully! We'll notify you when it's prepared. Order #${data.orderId}`, 'success');
            setItems('');
            setCustomerId('');
            setSelectedRestaurant('');
            fetchData();
         } else {
            const errText = await res.text();
            console.error('Order failed:', errText);
            showMessage('Order failed', 'error');
         }
      } catch (err) {
         console.error('Network error placing order:', err);
         showMessage('Network error', 'error');
      } finally {
         setLoading(false);
      }
   };

   const placeBatchOrders = async () => {
      if (!restaurants || restaurants.length === 0) {
         showMessage('No restaurants available to create batch orders', 'error');
         return;
      }
      setLoading(true);
      try {
         const batchOrders = [];
         const restaurantList = restaurants.filter(r => r.isOpen);
         if (restaurantList.length === 0) {
            showMessage('No open restaurants available for batch creation', 'error');
            setLoading(false);
            return;
         }

         const streetNames = ['Oak', 'Pine', 'Maple', 'Elm'];
         for (let i = 0; i < batchSize; i++) {
            const restaurant = restaurantList[Math.floor(Math.random() * restaurantList.length)];
            const itemCount = Math.floor(Math.random() * 3) + 1;
            const orderItems = [];
            for (let j = 0; j < itemCount; j++) {
               orderItems.push(`Item ${j + 1}`);
            }

            batchOrders.push({
               restaurant: restaurant.name,
               items: orderItems,
               address: `${Math.floor(Math.random() * 999) + 1} ${streetNames[Math.floor(Math.random() * streetNames.length)]} St`,
               amount: Math.floor(Math.random() * 50) + 15
            });
         }

         const res = await fetch(`${API_BASE}/orders/batch`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ orders: batchOrders })
         });

         if (res.ok) {
            const data = await res.json();
            showMessage(`Batch created! ${data.successfulOrders || batchSize}/${data.totalOrders || batchSize} orders placed`, 'success');
            fetchData();
         } else {
            const errText = await res.text();
            console.error('Batch failed:', errText);
            showMessage('Batch order failed', 'error');
         }
      } catch (err) {
         console.error('Network error batch:', err);
         showMessage('Network error', 'error');
      } finally {
         setLoading(false);
      }
   };

   const triggerElection = async (algorithm) => {
      setLoading(true);
      try {
         const res = await fetch(`${API_BASE}/election/${algorithm}`, {
            method: 'POST'
         });

         if (res.ok) {
            const data = await res.json();
            const algName = algorithm === 'bully' ? 'Quick Recovery Mode' : 'Balanced Rotation Mode';
            showMessage(`${algName} completed! New main hub: Delivery Hub ${data.newLeader}`, 'success');
            fetchData();
         } else {
            showMessage('Reassign Main Hub failed', 'error');
         }
      } catch (err) {
         console.error('Election error:', err);
         showMessage('Reassign Main Hub failed', 'error');
      } finally {
         setLoading(false);
      }
   };

   const simulateNodeFailure = async (nodeId) => {
      setLoading(true);
      try {
         const res = await fetch(`${API_BASE}/node/fail`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ nodeId })
         });

         if (res.ok) {
            showMessage(`Delivery Hub ${nodeId} failure simulated`, 'success');
            fetchData();
         } else {
            showMessage('Failure simulation error', 'error');
         }
      } catch (err) {
         console.error('Simulate failure error:', err);
         showMessage('Failure simulation error', 'error');
      } finally {
         setLoading(false);
      }
   };

   const showMessage = (msg, type) => {
      setMessage({ text: msg, type });
      setTimeout(() => setMessage(null), 4000);
   };

   const formatTime = (ms) => {
      if (!ms && ms !== 0) return '0s';
      const seconds = Math.floor(ms / 1000);
      const minutes = Math.floor(seconds / 60);
      if (minutes > 0) return `${minutes}m ${seconds % 60}s`;
      return `${seconds}s`;
   };

   const formatUptime = (ms) => {
      if (!ms && ms !== 0) return '0s';
      const seconds = Math.floor(ms / 1000);
      const minutes = Math.floor(seconds / 60);
      const hours = Math.floor(minutes / 60);
      if (hours > 0) return `${hours}h ${minutes % 60}m`;
      if (minutes > 0) return `${minutes}m`;
      return `${seconds}s`;
   };

   const leader = nodes.find(n => n.isLeader);
   const activeOrders = orders.filter(o => o.state !== 'DELIVERED' && o.state !== 'CANCELLED');
   const deliveredOrders = orders.filter(o => o.state === 'DELIVERED');

   return (
      <div className="min-h-screen bg-gradient-to-br from-orange-50 via-red-50 to-pink-50 p-6">
         <div className="max-w-7xl mx-auto">
            <div className="bg-white rounded-2xl shadow-xl p-6 mb-6">
               <div className="flex items-center justify-between">
                  <div>
                     <h1 className="text-4xl font-bold text-gray-800 flex items-center gap-3">
                        <ShoppingCart className="text-orange-500" size={36} /> Zwiggy

                     </h1>
                     <p className="text-gray-600 mt-2 text-lg">Distributed Food Delivery Platform</p>
                  </div>
                  <button onClick={fetchData} className="p-3 bg-orange-500 text-white rounded-xl hover:bg-orange-600 transition transform hover:scale-105">
                     <RefreshCw size={24} />
                  </button>
               </div>
            </div>

            {message && (
               <div className={`mb-6 p-4 rounded-xl shadow-lg ${message.type === 'success' ? 'bg-green-100 text-green-800 border-2 border-green-300' : 'bg-red-100 text-red-800 border-2 border-red-300'}`}>
                  <div className="flex items-center gap-2">
                     {message.type === 'success' ? <CheckCircle size={20} /> : <AlertCircle size={20} />}
                     <span className="font-semibold">{message.text}</span>
                  </div>
               </div>
            )}

            <div className="grid grid-cols-1 md:grid-cols-4 gap-4 mb-6">
               <div className="bg-gradient-to-br from-blue-500 to-blue-600 rounded-xl shadow-lg p-6 text-white">
                  <div className="flex items-center justify-between mb-2">
                     <Server size={32} />
                     <span className="text-3xl font-bold">{nodes.length}</span>
                  </div>
                  <p className="text-blue-100 font-semibold">Active Delivery Hubs</p>
                  <p className="text-sm text-blue-200 mt-1">We're delivering from {nodes.length} hubs near you</p>
               </div>

               <div className="bg-gradient-to-br from-green-500 to-green-600 rounded-xl shadow-lg p-6 text-white">
                  <div className="flex items-center justify-between mb-2">
                     <Package size={32} />
                     <span className="text-3xl font-bold">{systemStatus.totalOrders || 0}</span>
                  </div>
                  <p className="text-green-100 font-semibold">Total Orders Delivered</p>
                  <p className="text-sm text-green-200 mt-1">{systemStatus.totalOrders || 0} meals delivered this week</p>
               </div>

               <div className="bg-gradient-to-br from-yellow-500 to-orange-500 rounded-xl shadow-lg p-6 text-white">
                  <div className="flex items-center justify-between mb-2">
                     <Truck size={32} />
                     <span className="text-3xl font-bold">{activeOrders.length}</span>
                  </div>
                  <p className="text-yellow-100 font-semibold">Ongoing Deliveries</p>
                  <p className="text-sm text-yellow-200 mt-1">{activeOrders.length} deliveries currently on the way</p>
               </div>

               <div className="bg-gradient-to-br from-purple-500 to-purple-600 rounded-xl shadow-lg p-6 text-white">
                  <div className="flex items-center justify-between mb-2">
                     <TrendingUp size={32} />
                     <span className="text-3xl font-bold">{systemStatus.etaAccuracy ? Math.round(systemStatus.etaAccuracy) : 0}%</span>
                  </div>
                  <p className="text-purple-100 font-semibold">On-Time Delivery Rate</p>
                  <p className="text-sm text-purple-200 mt-1">{systemStatus.etaAccuracy ? Math.round(systemStatus.etaAccuracy) : 0}% of orders delivered on time</p>
               </div>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-6">
               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-xl mb-4 flex items-center gap-2">
                     <Zap className="text-yellow-500" size={24} />
                     Reassign Main Hub
                  </h3>
                  <div className="space-y-3">
                     <button onClick={() => triggerElection('bully')} disabled={loading} className="w-full py-3 bg-blue-500 text-white font-semibold rounded-lg hover:bg-blue-600 disabled:opacity-50 transition">
                        Quick Recovery Mode
                     </button>
                     <button onClick={() => triggerElection('ring')} disabled={loading} className="w-full py-3 bg-purple-500 text-white font-semibold rounded-lg hover:bg-purple-600 disabled:opacity-50 transition">
                        Balanced Rotation Mode
                     </button>
                  </div>
               </div>

               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-xl mb-4 flex items-center gap-2">
                     <Clock className="text-blue-500" size={24} />
                     Batch Orders
                  </h3>
                  <div className="mb-3">
                     <label className="block text-sm font-medium text-gray-700 mb-2">Batch Size: {batchSize}</label>
                     <input type="range" min="1" max="20" value={batchSize} onChange={(e) => setBatchSize(parseInt(e.target.value, 10))} className="w-full" />
                  </div>
                  <button onClick={placeBatchOrders} disabled={loading} className="w-full py-3 bg-indigo-500 text-white font-semibold rounded-lg hover:bg-indigo-600 disabled:opacity-50 transition">
                     Create {batchSize} Orders
                  </button>
               </div>

               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-xl mb-4 flex items-center gap-2">
                     <Users className="text-green-500" size={24} />
                     System Status
                  </h3>
                  <div className="space-y-2 text-sm">
                     <div className="flex justify-between">
                        <span className="text-gray-600">Active Delivery Hubs:</span>
                        <span className="font-semibold">{nodes.length}</span>
                     </div>
                     <div className="flex justify-between">
                        <span className="text-gray-600">Current Main Hub:</span>
                        <span className="font-semibold text-orange-600">{leader ? `Delivery Hub ${leader.nodeId}` : 'None'}</span>
                     </div>
                     <div className="flex justify-between">
                        <span className="text-gray-600">Restaurants:</span>
                        <span className="font-semibold">{restaurants.length}</span>
                     </div>
                     <div className="flex justify-between">
                        <span className="text-gray-600">Delivered:</span>
                        <span className="font-semibold text-green-600">{deliveredOrders.length}</span>
                     </div>
                  </div>
               </div>
            </div>

            <div className="bg-white rounded-xl shadow-lg p-6 mb-6">
               <h2 className="text-2xl font-bold mb-4 flex items-center gap-2">
                  <Server className="text-blue-500" size={28} />
                  Delivery Hubs
               </h2>
               <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
                  {nodes.map(node => (
                     <div key={node.nodeId} className={`p-5 rounded-xl border-2 transition transform hover:scale-105 ${node.isLeader ? 'border-orange-500 bg-gradient-to-br from-orange-50 to-red-50 shadow-lg' : 'border-gray-200 bg-gray-50'}`}>
                        <div className="flex items-center justify-between mb-3">
                           <h3 className="font-bold text-xl">Delivery Hub {node.nodeId}</h3>
                           {node.isLeader && <span className="px-3 py-1 bg-orange-500 text-white text-xs font-bold rounded-full animate-pulse">MAIN HUB</span>}
                        </div>
                        <div className="space-y-2 text-sm">
                           <div className="flex justify-between">
                              <span className="text-gray-600">Current Load:</span>
                              <span className="font-bold">{node.load}</span>
                           </div>
                           <div className="flex justify-between">
                              <span className="text-gray-600">Total Orders:</span>
                              <span className="font-bold">{node.totalOrders}</span>
                           </div>
                           <div className="flex justify-between">
                              <span className="text-gray-600">Processed:</span>
                              <span className="font-bold text-green-600">{node.ordersProcessed}</span>
                           </div>
                           <div className="flex justify-between">
                              <span className="text-gray-600">Uptime:</span>
                              <span className="font-mono text-xs">{formatUptime(node.uptime)}</span>
                           </div>
                        </div>
                        {node.isLeader && (
                           <button onClick={() => simulateNodeFailure(node.nodeId)} className="mt-3 w-full py-2 bg-red-500 text-white text-sm font-semibold rounded-lg hover:bg-red-600 transition">
                              Simulate Failure
                           </button>
                        )}
                     </div>
                  ))}
               </div>
            </div>

            <div className="bg-white rounded-xl shadow-lg mb-6">
               <div className="flex border-b">
                  <button onClick={() => setActiveTab('place')} className={`flex-1 py-4 px-6 font-semibold transition ${activeTab === 'place' ? 'bg-orange-500 text-white' : 'text-gray-600 hover:bg-gray-100'}`}>
                     Place Order
                  </button>
                  <button onClick={() => setActiveTab('orders')} className={`flex-1 py-4 px-6 font-semibold transition ${activeTab === 'orders' ? 'bg-orange-500 text-white' : 'text-gray-600 hover:bg-gray-100'}`}>
                     Track My Orders ({activeOrders.length})
                  </button>
                  <button onClick={() => setActiveTab('all')} className={`flex-1 py-4 px-6 font-semibold transition ${activeTab === 'all' ? 'bg-orange-500 text-white' : 'text-gray-600 hover:bg-gray-100'}`}>
                     Order History ({orders.length})
                  </button>
                  <button onClick={() => setActiveTab('restaurants')} className={`flex-1 py-4 px-6 font-semibold transition ${activeTab === 'restaurants' ? 'bg-orange-500 text-white' : 'text-gray-600 hover:bg-gray-100'}`}>
                     Restaurants
                  </button>
               </div>

               <div className="p-6">
                  {activeTab === 'place' && (
                     <div className="max-w-2xl mx-auto space-y-4">
                        <div>
                           <label className="block text-sm font-medium text-gray-700 mb-2">Your Name (optional)</label>
                           <input type="text" value={customerId} onChange={(e) => setCustomerId(e.target.value)} placeholder="Auto-generated if empty" className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent" />
                        </div>
                        <div>
                           <label className="block text-sm font-medium text-gray-700 mb-2">Choose Restaurant</label>
                           <select value={selectedRestaurant} onChange={(e) => setSelectedRestaurant(e.target.value)} className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent">
                              <option value="">Choose a restaurant...</option>
                              {restaurants.filter(r => r.isOpen).map(r => (
                                 <option key={r.name} value={r.name}>{r.name} - {r.cuisine} ({r.rating} stars)</option>
                              ))}
                           </select>
                        </div>
                        <div>
                           <label className="block text-sm font-medium text-gray-700 mb-2">What would you like to order?</label>
                           <input type="text" value={items} onChange={(e) => setItems(e.target.value)} placeholder="e.g., Burger, Fries, Coke" className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent" />
                        </div>
                        <div>
                           <label className="block text-sm font-medium text-gray-700 mb-2">Delivery Address</label>
                           <input type="text" value={address} onChange={(e) => setAddress(e.target.value)} placeholder="123 Main St" className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent" />
                        </div>
                        <div>
                           <label className="block text-sm font-medium text-gray-700 mb-2">Total Amount (₹)</label>
                           <input type="number" step="0.01" value={amount} onChange={(e) => setAmount(parseFloat(e.target.value || 0))} className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent" />
                        </div>
                        <button onClick={placeOrder} disabled={loading} className="w-full py-4 bg-orange-500 text-white font-bold text-lg rounded-lg hover:bg-orange-600 disabled:opacity-50 transition transform hover:scale-105">
                           {loading ? 'Placing Order...' : 'Confirm Order'}
                        </button>
                     </div>
                  )}

                  {activeTab === 'orders' && (
                     <div className="space-y-4 max-h-96 overflow-y-auto">
                        {activeOrders.length === 0 ? (
                           <p className="text-center text-gray-500 py-8">No active orders</p>
                        ) : (
                           activeOrders.map(order => {
                              const StateIcon = OrderStateIcons[order.state] || Package;
                              const colorClass = OrderStateColors[order.state] || 'bg-gray-400';
                              const stateText = OrderStateDisplay[order.state] || order.state;
                              return (
                                 <div key={order.orderId} className="border-2 border-gray-200 rounded-xl p-5 hover:border-orange-300 transition">
                                    <div className="flex items-start justify-between mb-3">
                                       <div>
                                          <h3 className="font-bold text-lg">Order #{order.orderId}</h3>
                                          <p className="text-sm text-gray-600">{order.restaurant}</p>
                                       </div>
                                       <div className="flex items-center gap-2">
                                          <StateIcon className={`${colorClass.replace('bg-', 'text-')}`} size={20} />
                                          <span className={`px-3 py-1 ${colorClass} text-white text-sm font-bold rounded-full`}>{stateText}</span>
                                       </div>
                                    </div>
                                    <div className="mb-3">
                                       <div className="flex justify-between text-xs text-gray-600 mb-1">
                                          <span>Progress</span>
                                          <span>{order.progress ?? 0}%</span>
                                       </div>
                                       <div className="w-full bg-gray-200 rounded-full h-3">
                                          <div className={`h-3 rounded-full ${colorClass} transition-all duration-500`} style={{ width: `${order.progress ?? 0}%` }} />
                                       </div>
                                    </div>
                                    <div className="grid grid-cols-2 gap-4 text-sm">
                                       <div>
                                          <span className="text-gray-600">Delivery Hub:</span>
                                          <span className="ml-2 font-bold">Hub {order.assignedNodeId ?? 'N/A'}</span>
                                       </div>
                                       <div>
                                          <span className="text-gray-600">Items:</span>
                                          <span className="ml-2 font-semibold">{(order.items || []).join(', ')}</span>
                                       </div>
                                       <div>
                                          <span className="text-gray-600">Amount:</span>
                                          <span className="ml-2 font-bold text-green-600">₹{(order.totalAmount ?? order.amount ?? 0).toFixed(2)}</span>
                                       </div>
                                       {order.remainingTime > 0 && (
                                          <div>
                                             <span className="text-gray-600">Estimated Delivery Time:</span>
                                             <span className="ml-2 font-bold text-orange-600">{formatTime(order.remainingTime)}</span>
                                          </div>
                                       )}
                                    </div>
                                 </div>
                              );
                           })
                        )}
                     </div>
                  )}

                  {activeTab === 'all' && (
                     <div className="space-y-3 max-h-96 overflow-y-auto">
                        {orders.length === 0 ? (
                           <p className="text-center text-gray-500 py-8">No orders yet</p>
                        ) : (
                           orders.map(order => {
                              const StateIcon = OrderStateIcons[order.state] || Package;
                              const colorClass = OrderStateColors[order.state] || 'bg-gray-400';
                              const stateText = OrderStateDisplay[order.state] || order.state;
                              return (
                                 <div key={order.orderId} className="border border-gray-200 rounded-lg p-4 hover:border-orange-300 transition">
                                    <div className="flex items-center justify-between">
                                       <div className="flex items-center gap-3">
                                          <StateIcon className={`${colorClass.replace('bg-', 'text-')}`} size={18} />
                                          <div>
                                             <p className="font-bold">Order #{order.orderId}</p>
                                             <p className="text-sm text-gray-600">{order.restaurant}</p>
                                          </div>
                                       </div>
                                       <div className="text-right">
                                          <span className={`px-2 py-1 ${colorClass} text-white text-xs font-bold rounded`}>{stateText}</span>
                                          <p className="text-xs text-gray-500 mt-1">Hub {order.assignedNodeId ?? 'N/A'}</p>
                                       </div>
                                    </div>
                                 </div>
                              );
                           })
                        )}
                     </div>
                  )}

                  {activeTab === 'restaurants' && (
                     <div className="grid grid-cols-1 md:grid-cols-2 gap-4 max-h-96 overflow-y-auto">
                        {restaurants.map(restaurant => (
                           <div key={restaurant.name} className={`p-5 border-2 rounded-xl transition transform hover:scale-105 ${restaurant.isOpen ? 'border-gray-200 hover:border-orange-300' : 'border-red-200 bg-red-50 opacity-60'}`}>
                              <div className="flex items-start justify-between mb-3">
                                 <div>
                                    <h3 className="font-bold text-lg">{restaurant.name}</h3>
                                    <p className="text-sm text-gray-600">{restaurant.cuisine}</p>
                                 </div>
                                 <span className={`px-3 py-1 text-xs font-bold rounded-full ${restaurant.isOpen ? 'bg-green-100 text-green-800' : 'bg-red-100 text-red-800'}`}>
                                    {restaurant.isOpen ? 'OPEN' : 'CLOSED'}
                                 </span>
                              </div>
                              <div className="space-y-2 text-sm">
                                 <div className="flex items-center gap-2">
                                    <span className="text-yellow-500">★</span>
                                    <span className="font-semibold">{restaurant.rating}</span>
                                    <span className="text-gray-500">• {restaurant.deliveryTime}</span>
                                 </div>
                                 <div className="flex justify-between">
                                    <span className="text-gray-600">Avg Prep Time:</span>
                                    <span className="font-semibold">{restaurant.avgPreparationTime} min</span>
                                 </div>
                                 <div className="flex justify-between">
                                    <span className="text-gray-600">Current Orders:</span>
                                    <span className="font-bold text-orange-600">{restaurant.currentOrders}</span>
                                 </div>
                              </div>
                           </div>
                        ))}
                     </div>
                  )}
               </div>
            </div>

            <div className="bg-gradient-to-r from-blue-50 to-indigo-50 border-2 border-blue-200 rounded-xl p-6">
               <h3 className="font-bold text-xl mb-4 text-blue-900">System Architecture & Features</h3>
               <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-sm">
                  <div>
                     <h4 className="font-bold text-blue-800 mb-2">Core Components</h4>
                     <ul className="space-y-1 text-gray-700">
                        <li>• <strong>Batch Processing:</strong> Concurrent order creation</li>
                        <li>• <strong>State Management:</strong> RECEIVED → PREPARING → OUT_FOR_DELIVERY → DELIVERED</li>
                        <li>• <strong>Load Balancing:</strong> Least-loaded hub assignment</li>
                        <li>• <strong>Failure Recovery:</strong> Automatic main hub takeover & state sync</li>
                        <li>• <strong>Predictive ETA:</strong> ML-based delivery time estimation</li>
                        <li>• <strong>Order Replication:</strong> Main hub broadcasts to backups for consistency</li>
                        <li>• <strong>Logical Time Sync:</strong> Lamport clocks for ordering events</li>
                     </ul>
                  </div>

                  <div>
                     <h4 className="font-bold text-blue-800 mb-2">Advanced Features</h4>
                     <ul className="space-y-1 text-gray-700">
                        <li>• <strong>RMI Communication:</strong> Inter-hub messaging via Java RMI (or RPC)</li>
                        <li>• <strong>Reassign Main Hub:</strong> Quick Recovery Mode & Balanced Rotation Mode for hub selection</li>
                        <li>• <strong>Order Replication & Durability:</strong> Main hub writes replicated to backups before ack</li>
                        <li>• <strong>Load-aware Assignment:</strong> Assign orders to least-loaded hubs to improve throughput</li>
                        <li>• <strong>Metrics & Telemetry:</strong> ETA accuracy, hub load, orders processed, etc.</li>
                        <li>• <strong>Graceful Degradation:</strong> Continue processing with fewer hubs; local retries for transient failures</li>
                     </ul>
                  </div>
               </div>
            </div>
         </div>
      </div>
   );
}

