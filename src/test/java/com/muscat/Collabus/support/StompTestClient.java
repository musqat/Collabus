package com.muscat.Collabus.support;

import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;

/**
 * 받은 메시지를 큐에 쌓는 테스트용 STOMP 클라이언트
 */
public class StompTestClient implements AutoCloseable {

  private final WebSocketStompClient client;
  private final StompSession session;
  private final BlockingQueue<Map<String, Object>> received = new LinkedBlockingQueue<>();

  private StompTestClient(WebSocketStompClient client, StompSession session) {
    this.client = client;
    this.session = session;
  }

  // 토큰을 실어 /ws 에 연결
  public static StompTestClient connect(int port, String accessToken) throws Exception {
    WebSocketStompClient client = new WebSocketStompClient(
        new SockJsClient(List.of(new WebSocketTransport(new StandardWebSocketClient()))));
    client.setMessageConverter(new MappingJackson2MessageConverter());

    StompHeaders connectHeaders = new StompHeaders();
    connectHeaders.add("Authorization", "Bearer " + accessToken);

    StompSession session = client.connectAsync("http://localhost:" + port + "/ws",
            new WebSocketHttpHeaders(), connectHeaders, new StompSessionHandlerAdapter() { })
        .get(5, TimeUnit.SECONDS);
    return new StompTestClient(client, session);
  }

  // 받은 메시지를 큐에 쌓는 구독
  public void subscribe(String destination) {
    session.subscribe(destination, new StompFrameHandler() {
      @Override
      public Type getPayloadType(StompHeaders headers) {
        return Map.class;
      }

      @Override
      @SuppressWarnings("unchecked")
      public void handleFrame(StompHeaders headers, Object payload) {
        received.add((Map<String, Object>) payload);
      }
    });
  }

  // 기다린 시간 안에 온 메시지, 없으면 null
  public Map<String, Object> next(long timeoutMillis) throws InterruptedException {
    return received.poll(timeoutMillis, TimeUnit.MILLISECONDS);
  }

  public boolean isConnected() {
    return session.isConnected();
  }

  @Override
  public void close() {
    if (session.isConnected()) {
      session.disconnect();
    }
    client.stop();
  }
}
