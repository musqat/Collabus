import { beforeEach, describe, expect, it, vi } from 'vitest';

const stomp = vi.hoisted(() => ({ config: null, subscribed: [] }));

vi.mock('sockjs-client', () => ({ default: vi.fn() }));
vi.mock('@stomp/stompjs', () => ({
  Client: class {
    constructor(config) {
      stomp.config = config;
    }

    activate() {}

    deactivate() {}

    subscribe(destination, callback) {
      const entry = { destination, callback, unsubscribe: vi.fn() };
      stomp.subscribed.push(entry);
      return entry;
    }
  },
}));

const { webSocketClient } = await import('./websocket');

describe('실시간 연결 구독', () => {
  beforeEach(() => {
    webSocketClient.disconnect();
    stomp.subscribed = [];
  });

  it('연결 전에 한 구독은 연결되면 보낸다', () => {
    const handler = vi.fn();
    const unsubscribe = webSocketClient.subscribe('/topic/workspaces/3', handler);
    webSocketClient.connect();
    expect(stomp.subscribed).toHaveLength(0);

    stomp.config.onConnect();
    stomp.subscribed[0].callback({ body: '{"workspaceId":3}' });

    expect(stomp.subscribed[0].destination).toBe('/topic/workspaces/3');
    expect(handler).toHaveBeenCalledWith({ workspaceId: 3 });
    unsubscribe();
  });

  it('다시 연결되면 남은 구독을 다시 보낸다', () => {
    const unsubscribe = webSocketClient.subscribe('/topic/workspaces/3', vi.fn());
    webSocketClient.connect();
    stomp.config.onConnect();
    stomp.config.onConnect();

    expect(stomp.subscribed.map((s) => s.destination))
      .toEqual(['/topic/workspaces/3', '/topic/workspaces/3']);
    unsubscribe();
  });

  it('같은 주소의 마지막 구독을 풀 때만 해제한다', () => {
    webSocketClient.connect();
    stomp.config.onConnect();
    const first = webSocketClient.subscribe('/topic/workspaces/3', vi.fn());
    const second = webSocketClient.subscribe('/topic/workspaces/3', vi.fn());

    first();
    expect(stomp.subscribed[0].unsubscribe).not.toHaveBeenCalled();
    second();
    expect(stomp.subscribed[0].unsubscribe).toHaveBeenCalledTimes(1);
  });

  it('연결 때마다 지금 토큰을 싣는다', () => {
    localStorage.setItem('accessToken', 'new-token');
    webSocketClient.connect();
    stomp.config.beforeConnect();

    expect(webSocketClient.client.connectHeaders.Authorization).toBe('Bearer new-token');
  });
});
