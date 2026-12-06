package com.linkgather.app.ws;

import com.linkgather.common.auth.JwtTokenService;
import com.linkgather.common.auth.TokenClaims;
import com.linkgather.common.auth.TokenType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.util.Map;

/** 浏览器 WebSocket 不能带请求头，用 ?token= 传 access token。 */
@RequiredArgsConstructor
public class AuthHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtTokenService jwtTokenService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = queryParam(request.getURI(), "token");
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            TokenClaims claims = jwtTokenService.parse(token, TokenType.ACCESS);
            attributes.put("userId", claims.userId());
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }

    private String queryParam(URI uri, String name) {
        String query = uri.getQuery();
        if (query == null) {
            return null;
        }
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0 && name.equals(pair.substring(0, idx))) {
                return java.net.URLDecoder.decode(pair.substring(idx + 1), java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        return null;
    }
}
