package com.game.buildingstory.service;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 기업 화면 1회 렌더링(CompanyPageModelAssembler) 구간에서만 활성화되는 읽기 전용 요청 캐시.
 *
 * <p>try-with-resources로 스코프가 닫히면 즉시 ThreadLocal을 제거하므로
 * POST 명령·월 정산·틱 처리·테스트 트랜잭션에서 낡은 데이터가 남을 위험이 없다.</p>
 */
public final class CompanyReadCache {
    private static final ThreadLocal<ScopeData> CURRENT = new ThreadLocal<>();

    private CompanyReadCache() {
    }

    public static Scope openScope(Long playerId, Long companyId) {
        ScopeData previous = CURRENT.get();
        ScopeData next = new ScopeData(playerId, companyId);
        CURRENT.set(next);
        return () -> {
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        };
    }

    @SuppressWarnings("unchecked")
    public static <T> T forCompany(Long companyId, String key, Supplier<T> loader) {
        ScopeData scope = CURRENT.get();
        if (scope == null || companyId == null || !companyId.equals(scope.companyId)) {
            return loader.get();
        }
        String fullKey = "c:" + key;
        if (scope.values.containsKey(fullKey)) {
            return (T) scope.values.get(fullKey);
        }
        T loaded = loader.get();
        scope.values.put(fullKey, loaded);
        return loaded;
    }

    public static boolean isActiveForPlayer(Long playerId) {
        ScopeData scope = CURRENT.get();
        return scope != null && playerId != null && playerId.equals(scope.playerId);
    }

    @SuppressWarnings("unchecked")
    public static <T> T forPlayer(Long playerId, String key, Supplier<T> loader) {
        ScopeData scope = CURRENT.get();
        if (scope == null || playerId == null || !playerId.equals(scope.playerId)) {
            return loader.get();
        }
        String fullKey = "p:" + key;
        if (scope.values.containsKey(fullKey)) {
            return (T) scope.values.get(fullKey);
        }
        T loaded = loader.get();
        scope.values.put(fullKey, loaded);
        return loaded;
    }

    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    private static final class ScopeData {
        final Long playerId;
        final Long companyId;
        final Map<String, Object> values = new HashMap<>();

        ScopeData(Long playerId, Long companyId) {
            this.playerId = playerId;
            this.companyId = companyId;
        }
    }
}
