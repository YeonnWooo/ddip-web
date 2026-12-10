package com.ddip.backend.common.security.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class TokenBlackListService {

    private final RedisTemplate<String, String> redisTemplate;
    private static final String BLACKLIST_PREFIX = "blacklist:";

    public void addToBlackList(String token, long expirationTime) {
        // 조회(isBlackListed)와 같은 키를 써야 한다. 문자열 "BLACKLIST_PREFIX" 를 키로 쓰던 기존 코드는
        // 모든 로그아웃이 한 키를 덮어쓰고 조회 키와도 달라, 로그아웃한 토큰이 만료 전까지 계속 유효했다.
        if (expirationTime <= 0) return;
        redisTemplate.opsForValue().set(BLACKLIST_PREFIX + token, "logout", expirationTime, TimeUnit.MILLISECONDS);
    }

    public boolean isBlackListed(String token) {
        String key = BLACKLIST_PREFIX + token;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }
}
