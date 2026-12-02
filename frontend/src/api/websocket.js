import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

const WS_URL = import.meta.env.VITE_WS_BASE_URL;

class WebSocketClient {
  constructor() {
    this.client = null;
    this.connected = false;
    // 주소별 받는 함수 목록. 다시 연결되면 모두 다시 구독
    this.handlers = new Map();
    this.subscriptions = new Map();
  }

  connect() {
    if (this.client) return;

    this.client = new Client({
      webSocketFactory: () => new SockJS(WS_URL),
      // 다시 연결할 때마다 지금 토큰으로 인증
      beforeConnect: () => {
        this.client.connectHeaders = {
          Authorization: `Bearer ${localStorage.getItem('accessToken')}`,
        };
      },
      reconnectDelay: 5000,
      heartbeatIncoming: 4000,
      heartbeatOutgoing: 4000,

      onConnect: () => {
        this.connected = true;
        this.subscriptions.clear();
        this.handlers.forEach((_, destination) => this.subscribeOnClient(destination));
      },

      onStompError: (frame) => {
        console.error('WebSocket STOMP error:', frame);
        this.connected = false;
      },

      onWebSocketClose: () => {
        this.connected = false;
      },

      onDisconnect: () => {
        this.connected = false;
      },
    });

    this.client.activate();
  }

  // 주소 구독과 해제 함수 반환, 연결 전이면 연결된 뒤 구독
  subscribe(destination, handler) {
    const handlers = this.handlers.get(destination) ?? new Set();
    handlers.add(handler);
    this.handlers.set(destination, handlers);
    if (this.connected && !this.subscriptions.has(destination)) {
      this.subscribeOnClient(destination);
    }

    return () => {
      handlers.delete(handler);
      if (handlers.size > 0) return;
      this.handlers.delete(destination);
      this.subscriptions.get(destination)?.unsubscribe();
      this.subscriptions.delete(destination);
    };
  }

  subscribeOnClient(destination) {
    const subscription = this.client.subscribe(destination, (message) => {
      const body = JSON.parse(message.body);
      this.handlers.get(destination)?.forEach((handler) => handler(body));
    });
    this.subscriptions.set(destination, subscription);
  }

  disconnect() {
    if (this.client) {
      this.subscriptions.forEach((sub) => sub.unsubscribe());
      this.subscriptions.clear();
      this.client.deactivate();
      this.client = null;
      this.connected = false;
    }
  }

  isConnected() {
    return this.connected;
  }
}

export const webSocketClient = new WebSocketClient();
