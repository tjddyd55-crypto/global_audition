package com.audition.platform.application.org;

/**
 * 정산·국가 워크스페이스 usage가 공유하는 PAID 로트 필터.
 * MOCK/TEST ledger 환경 로트의 allocation 은 집계에 넣지 않는다.
 */
public final class SettlementCreditLotSql {

    private SettlementCreditLotSql() {
    }

  /** {@code credit_lot_allocations} 조인 alias (예: {@code al}, {@code a}). */
    public static String allocationJoinExcludesMockTestLots(String allocationAlias) {
        return """
                  AND NOT EXISTS (
                    SELECT 1 FROM credit_lots lx
                    WHERE lx.id = %s.lot_id AND lx.ledger_environment IN ('MOCK', 'TEST')
                  )""".formatted(allocationAlias);
    }
}