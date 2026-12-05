package dev.kride.minecraft.core;

import java.util.Optional;
import java.util.UUID;

/** KRIDE 서버와 주고받는 일. 실제 구현은 HttpKrideBackend, 시험에서는 흉내 낸 것을 쓴다. 모두 시간이 걸리니 서버의 주 스레드 밖에서 부른다. */
public interface KrideBackend {
    enum LinkResult {
        /** 이어졌다. */
        LINKED,
        /** 코드가 틀렸거나 시간이 지났다. */
        WRONG_CODE,
        /** KRIDE 서버가 연결 기능을 아직 열지 않았거나 이 서버의 열쇠가 틀렸다. */
        NOT_OPEN,
        /** 연결하지 못했다(네트워크 · 서버 오류). */
        FAILED
    }

    LinkResult link(String code, UUID player, String playerName);

    /** 이어진 플레이어의 블록. 이어지지 않은 플레이어면 비어 있다. 연결 오류는 BackendException. */
    Optional<PlayerBlocks> blocks(UUID player);

    Catalog catalog();

    class BackendException extends RuntimeException {
        public BackendException(String message, Throwable cause) { super(message, cause); }
    }
}
