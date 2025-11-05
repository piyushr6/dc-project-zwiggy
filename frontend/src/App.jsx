import React, { useState, useEffect } from 'react';
import { RefreshCw, Server, Clock, ShoppingCart, Users, Zap } from 'lucide-react';

const API_BASE = 'http://localhost:8080';

export default function FoodDeliveryPlatform() {
   const [nodes, setNodes] = useState([]);
   const [restaurants, setRestaurants] = useState([]);
   const [orders, setOrders] = useState([]);
   const [selectedRestaurant, setSelectedRestaurant] = useState('');
   const [items, setItems] = useState('');
   const [loading, setLoading] = useState(false);
   const [message, setMessage] = useState('');

   useEffect(() => {
      fetchData();
      const interval = setInterval(fetchData, 3000);
      return () => clearInterval(interval);
   }, []);

   const fetchData = async () => {
      try {
         const [nodesRes, restaurantsRes] = await Promise.all([
            fetch(`${API_BASE}/nodes`),
            fetch(`${API_BASE}/restaurants`)
         ]);

         if (nodesRes.ok) setNodes(await nodesRes.json());
         if (restaurantsRes.ok) setRestaurants(await restaurantsRes.json());
      } catch (err) {
         console.error('Fetch error:', err);
      }
   };

   const placeOrder = async () => {
      if (!selectedRestaurant || !items) {
         showMessage('Please select restaurant and items', 'error');
         return;
      }

      setLoading(true);
      try {
         const res = await fetch(`${API_BASE}/order`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
               restaurant: selectedRestaurant,
               items: items.split(',').map(i => i.trim())
            })
         });

         if (res.ok) {
            const data = await res.json();
            showMessage(`Order placed! ID: ${data.orderId}`, 'success');
            setSelectedRestaurant('');
            setItems('');
            fetchData();
         } else {
            showMessage('Order failed', 'error');
         }
      } catch (err) {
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
            showMessage(`${algorithm.toUpperCase()} election completed! New leader: Node ${data.newLeader}`, 'success');
            fetchData();
         }
      } catch (err) {
         showMessage('Election failed', 'error');
      } finally {
         setLoading(false);
      }
   };

   const tickClock = async () => {
      try {
         await fetch(`${API_BASE}/clock/tick`, { method: 'POST' });
         showMessage('Clock ticked', 'success');
         fetchData();
      } catch (err) {
         showMessage('Clock tick failed', 'error');
      }
   };

   const showMessage = (msg, type) => {
      setMessage({ text: msg, type });
      setTimeout(() => setMessage(''), 3000);
   };

   const leader = nodes.find(n => n.isLeader);

   return (
      <div className="min-h-screen bg-gradient-to-br from-orange-50 to-red-50 p-8">
         <div className="max-w-7xl mx-auto">
            {/* Header */}
            <div className="bg-white rounded-xl shadow-lg p-6 mb-6">
               <div className="flex items-center justify-between">
                  <div>
                     <h1 className="text-3xl font-bold text-gray-800 flex items-center gap-2">
                        <ShoppingCart className="text-orange-500" size={32} />
                        Zwiggy
                     </h1>
                     <p className="text-gray-600 mt-2">Distributed Food Delivery Platform</p>
                  </div>
                  <button
                     onClick={fetchData}
                     className="p-3 bg-orange-500 text-white rounded-lg hover:bg-orange-600 transition"
                  >
                     <RefreshCw size={20} />
                  </button>
               </div>
            </div>

            {/* Message Alert */}
            {message && (
               <div className={`mb-6 p-4 rounded-lg ${message.type === 'success' ? 'bg-green-100 text-green-800' : 'bg-red-100 text-red-800'
                  }`}>
                  {message.text}
               </div>
            )}

            {/* System Controls */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-6 mb-6">
               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-lg mb-4 flex items-center gap-2">
                     <Zap className="text-yellow-500" size={20} />
                     Leader Election
                  </h3>
                  <div className="space-y-3">
                     <button
                        onClick={() => triggerElection('bully')}
                        disabled={loading}
                        className="w-full py-2 bg-blue-500 text-white rounded-lg hover:bg-blue-600 disabled:opacity-50 transition"
                     >
                        Trigger Bully Algorithm
                     </button>
                     <button
                        onClick={() => triggerElection('ring')}
                        disabled={loading}
                        className="w-full py-2 bg-purple-500 text-white rounded-lg hover:bg-purple-600 disabled:opacity-50 transition"
                     >
                        Trigger Ring Algorithm
                     </button>
                  </div>
               </div>

               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-lg mb-4 flex items-center gap-2">
                     <Clock className="text-blue-500" size={20} />
                     Lamport Clock
                  </h3>
                  <button
                     onClick={tickClock}
                     className="w-full py-2 bg-indigo-500 text-white rounded-lg hover:bg-indigo-600 transition"
                  >
                     Increment All Clocks
                  </button>
                  <div className="mt-4 text-sm text-gray-600">
                     Simulates distributed event synchronization
                  </div>
               </div>

               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h3 className="font-bold text-lg mb-4 flex items-center gap-2">
                     <Users className="text-green-500" size={20} />
                     System Status
                  </h3>
                  <div className="space-y-2 text-sm">
                     <div className="flex justify-between">
                        <span className="text-gray-600">Active Nodes:</span>
                        <span className="font-semibold">{nodes.length}</span>
                     </div>
                     <div className="flex justify-between">
                        <span className="text-gray-600">Current Leader:</span>
                        <span className="font-semibold text-orange-600">
                           {leader ? `Node ${leader.nodeId}` : 'None'}
                        </span>
                     </div>
                     <div className="flex justify-between">
                        <span className="text-gray-600">Restaurants:</span>
                        <span className="font-semibold">{restaurants.length}</span>
                     </div>
                  </div>
               </div>
            </div>

            {/* Nodes Grid */}
            <div className="bg-white rounded-xl shadow-lg p-6 mb-6">
               <h2 className="text-2xl font-bold mb-4 flex items-center gap-2">
                  <Server className="text-blue-500" size={24} />
                  Distributed Nodes
               </h2>
               <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
                  {nodes.map(node => (
                     <div
                        key={node.nodeId}
                        className={`p-4 rounded-lg border-2 ${node.isLeader
                              ? 'border-orange-500 bg-orange-50'
                              : 'border-gray-200 bg-gray-50'
                           }`}
                     >
                        <div className="flex items-center justify-between mb-2">
                           <h3 className="font-bold text-lg">Node {node.nodeId}</h3>
                           {node.isLeader && (
                              <span className="px-2 py-1 bg-orange-500 text-white text-xs rounded-full">
                                 LEADER
                              </span>
                           )}
                        </div>
                        <div className="space-y-1 text-sm">
                           <div className="flex justify-between">
                              <span className="text-gray-600">Lamport Clock:</span>
                              <span className="font-mono font-semibold">{node.lamportClock}</span>
                           </div>
                           <div className="flex justify-between">
                              <span className="text-gray-600">Orders:</span>
                              <span className="font-semibold">{node.orderCount}</span>
                           </div>
                           <div className="flex justify-between">
                              <span className="text-gray-600">Load:</span>
                              <span className="font-semibold">{node.load || 0}</span>
                           </div>
                        </div>
                     </div>
                  ))}
               </div>
            </div>

            {/* Order Placement */}
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h2 className="text-2xl font-bold mb-4">Place New Order</h2>
                  <div className="space-y-4">
                     <div>
                        <label className="block text-sm font-medium text-gray-700 mb-2">
                           Select Restaurant
                        </label>
                        <select
                           value={selectedRestaurant}
                           onChange={(e) => setSelectedRestaurant(e.target.value)}
                           className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent"
                        >
                           <option value="">Choose a restaurant...</option>
                           {restaurants.map(r => (
                              <option key={r.name} value={r.name}>
                                 {r.name} - {r.cuisine}
                              </option>
                           ))}
                        </select>
                     </div>

                     <div>
                        <label className="block text-sm font-medium text-gray-700 mb-2">
                           Items (comma-separated)
                        </label>
                        <input
                           type="text"
                           value={items}
                           onChange={(e) => setItems(e.target.value)}
                           placeholder="e.g., Burger, Fries, Coke"
                           className="w-full p-3 border border-gray-300 rounded-lg focus:ring-2 focus:ring-orange-500 focus:border-transparent"
                        />
                     </div>

                     <button
                        onClick={placeOrder}
                        disabled={loading}
                        className="w-full py-3 bg-orange-500 text-white font-semibold rounded-lg hover:bg-orange-600 disabled:opacity-50 transition"
                     >
                        {loading ? 'Placing Order...' : 'Place Order'}
                     </button>
                  </div>
               </div>

               <div className="bg-white rounded-xl shadow-lg p-6">
                  <h2 className="text-2xl font-bold mb-4">Available Restaurants</h2>
                  <div className="space-y-3 max-h-96 overflow-y-auto">
                     {restaurants.map(restaurant => (
                        <div
                           key={restaurant.name}
                           className="p-4 border border-gray-200 rounded-lg hover:border-orange-300 transition"
                        >
                           <h3 className="font-bold text-lg">{restaurant.name}</h3>
                           <p className="text-sm text-gray-600">{restaurant.cuisine}</p>
                           <div className="mt-2 flex items-center gap-2">
                              <span className="text-yellow-500">⭐</span>
                              <span className="text-sm font-semibold">{restaurant.rating}</span>
                              <span className="text-sm text-gray-500">• {restaurant.deliveryTime}</span>
                           </div>
                        </div>
                     ))}
                  </div>
               </div>
            </div>

            {/* System Info */}
            <div className="mt-6 bg-blue-50 border border-blue-200 rounded-xl p-6">
               <h3 className="font-bold text-lg mb-2">System Architecture</h3>
               <ul className="text-sm text-gray-700 space-y-1">
                  <li>• <strong>RMI Communication:</strong> Java RMI for inter-node messaging</li>
                  <li>• <strong>Leader Election:</strong> Bully and Ring algorithms for fault tolerance</li>
                  <li>• <strong>Replication:</strong> Leader replicates orders to all backup nodes</li>
                  <li>• <strong>Lamport Clocks:</strong> Logical time synchronization across nodes</li>
                  <li>• <strong>Load Balancing:</strong> Round-robin distribution of incoming requests</li>
               </ul>
            </div>
         </div>
      </div>
   );
}