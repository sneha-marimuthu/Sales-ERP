# Order Service Frontend Integration

Base URL:

```js
const ORDER_SERVICE_URL = 'http://localhost:8083';
```

Axios client:

```js
import axios from 'axios';

export const orderApi = axios.create({
  baseURL: 'http://localhost:8083',
});

orderApi.interceptors.request.use((config) => {
  const token = localStorage.getItem('accessToken');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});
```

Create order:

```js
export async function createOrder(payload) {
  const response = await orderApi.post('/orders', payload);
  return response.data;
}

await createOrder({
  userId: 7,
  items: [
    { productId: 101, quantity: 2, warehouse: 'MAIN' },
    { productId: 102, quantity: 1 }
  ]
});
```

Fetch orders:

```js
export async function getOrders() {
  const response = await orderApi.get('/orders');
  return response.data;
}

export async function getOrder(orderId) {
  const response = await orderApi.get(`/orders/${orderId}`);
  return response.data;
}

export async function getOrdersByUser(userId) {
  const response = await orderApi.get(`/orders/user/${userId}`);
  return response.data;
}
```

Update lifecycle status:

```js
export async function updateOrderStatus(orderId, status) {
  const response = await orderApi.put(`/orders/${orderId}/status`, { status });
  return response.data;
}

await updateOrderStatus(55, 'CONFIRMED');
```

Status dropdown example:

```jsx
const nextStatuses = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['PROCESSING', 'CANCELLED'],
  PROCESSING: ['SHIPPED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
};

function OrderStatusSelect({ order, onChanged }) {
  const allowed = nextStatuses[order.status] || [];

  if (!allowed.length) {
    return <span>{order.status}</span>;
  }

  return (
    <select
      defaultValue=""
      onChange={async (event) => {
        const status = event.target.value;
        if (!status) return;
        await updateOrderStatus(order.id, status);
        onChanged();
      }}
    >
      <option value="" disabled>Update status</option>
      {allowed.map((status) => (
        <option key={status} value={status}>{status}</option>
      ))}
    </select>
  );
}
```

Cancel order:

```js
export async function cancelOrder(orderId) {
  const response = await orderApi.put(`/orders/${orderId}/cancel`);
  return response.data;
}
```

Cancel order UI logic:

```jsx
function CancelOrderButton({ order, onCancelled }) {
  const canCancel = ['PENDING', 'CONFIRMED'].includes(order.status);

  return (
    <button
      disabled={!canCancel}
      onClick={async () => {
        await cancelOrder(order.id);
        onCancelled();
      }}
    >
      Cancel order
    </button>
  );
}
```

Fetch order history:

```js
export async function getOrderHistory(orderId) {
  const response = await orderApi.get(`/orders/${orderId}/history`);
  return response.data;
}
```

Admin dashboard integration:

```js
export async function loadAdminOrders() {
  const response = await orderApi.get('/orders');
  return response.data.data;
}

export async function openOrderDetails(orderId) {
  const [orderResponse, historyResponse] = await Promise.all([
    orderApi.get(`/orders/${orderId}`),
    orderApi.get(`/orders/${orderId}/history`),
  ]);

  return {
    order: orderResponse.data.data,
    history: historyResponse.data.data,
  };
}
```

Sample successful response:

```json
{
  "success": true,
  "message": "Order created successfully",
  "data": {
    "id": 55,
    "userId": 7,
    "totalAmount": 225.50,
    "status": "PENDING",
    "createdAt": "2026-05-24T10:00:00Z",
    "updatedAt": "2026-05-24T10:00:00Z",
    "items": [
      {
        "id": 1,
        "productId": 101,
        "quantity": 2,
        "price": 100.00,
        "subtotal": 200.00,
        "warehouse": "MAIN"
      }
    ]
  }
}
```
