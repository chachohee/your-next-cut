package com.yournextcut.support;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;

/** 실행된 SQL 수 세기. @IntegrationTest가 켠 Hibernate 통계를 읽음 (@IntegrationTest가 빈으로 등록) */
public class QueryCounter {

    private final Statistics statistics;

    public QueryCounter(EntityManagerFactory emf) {
        this.statistics = emf.unwrap(SessionFactory.class).getStatistics();
    }

    public void reset() {
        statistics.clear();
    }

    public long count() {
        return statistics.getPrepareStatementCount();
    }

    public long inserts() {
        return statistics.getEntityInsertCount();
    }

    public long updates() {
        return statistics.getEntityUpdateCount();
    }
}
