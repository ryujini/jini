package com.jinisoft.jinimemo.nearby

/**
 * 받는 쪽이 보낸 ACK 을 "한 번만" 꺼내 쓰도록 보관합니다.
 *
 * 예전에는 마지막 ACK 하나를 변수에 담아 두고 기다릴 때마다 그대로 돌려주었습니다.
 * 그래서 인사(HELLO)에 대한 ACK(`MORE`)를 받은 뒤 본문을 다 보내고 완료(DONE)를 보내면,
 * 새 ACK 가 오지 않아도 옛 `MORE` 를 다시 읽어 "완료가 아니다"로 판정했습니다.
 * 그 결과 텍스트 메모를 블루투스로 끝까지 보내고도 실패로 넘어가 Wi-Fi Direct 를 또 시도했습니다.
 *
 * 이제 꺼낸 ACK 는 곧바로 비우고, 완료를 기다릴 때는 중간의 `MORE` 를 버리고
 * `COMPLETE` 또는 `FAILED` 가 올 때까지 기다립니다.
 *
 * 안드로이드 클래스에 기대지 않는 순수 Kotlin 이라 단위 테스트로 확인합니다.
 */
class AckInbox {

    private var pending: NearbyAck? = null

    /** ACK 하나를 넣습니다(알림이 올 때마다). */
    @Synchronized
    fun offer(ack: NearbyAck) {
        pending = ack
    }

    /** 기다리지 않고, 있으면 하나 꺼냅니다. 꺼낸 ACK 는 다시 나오지 않습니다. */
    @Synchronized
    fun poll(): NearbyAck? {
        val ack = pending
        pending = null
        return ack
    }

    /**
     * 최종 응답(`COMPLETE`·`FAILED`)만 꺼냅니다.
     * 중간 상태(`MORE`)는 버리고 null 을 돌려주어, 부르는 쪽이 계속 기다리게 합니다.
     */
    @Synchronized
    fun pollFinal(): NearbyAck? {
        val ack = pending ?: return null
        pending = null
        return if (AckPolicy.isFinal(ack)) ack else null
    }

    /** 남아 있는 ACK 를 버립니다(새 전송을 시작할 때). */
    @Synchronized
    fun reset() {
        pending = null
    }

    /** 아직 쓰지 않은 ACK 가 있는지. */
    @Synchronized
    fun hasPending(): Boolean = pending != null
}

/** 받는 쪽 ACK 을 어떻게 볼지 정하는 규칙. */
object AckPolicy {

    /** 더 기다릴 필요가 없는 응답인지(다 받았거나, 받을 수 없다고 했거나). */
    fun isFinal(ack: NearbyAck?): Boolean =
        ack != null && (ack.status == AckStatus.COMPLETE || ack.status == AckStatus.FAILED)

    /**
     * 기다림이 끝났을 때 "보낸 것으로 볼지".
     *
     * 다 보낸 뒤 확인이 오지 않으면(시간 초과) 받는 쪽이 저장 중일 수 있으므로 보낸 것으로 봅니다.
     * 받을 수 없다는 응답(`FAILED`)만 실패로 봅니다.
     */
    fun countsAsSent(ack: NearbyAck?): Boolean =
        ack == null || ack.status == AckStatus.COMPLETE
}
