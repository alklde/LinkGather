package com.linkgather.app.ws;

import com.linkgather.common.auth.JwtTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final OrderNotifyHandler orderNotifyHandler;
    private final JwtTokenService jwtTokenService;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(orderNotifyHandler, "/ws/orders")
                .addInterceptors(new AuthHandshakeInterceptor(jwtTokenService))
                .setAllowedOriginPatterns("*");
    }
}
