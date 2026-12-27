package com.repository;

import com.entity.ClickEvent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClickEventRepository extends JpaRepository<ClickEvent, Long> {
    List<ClickEvent> findByShortCodeOrderByTimestampDesc(String shortCode, Limit limit);

    @Query("""
            select c.referrer as label, count(c) as total
            from ClickEvent c
            where c.shortCode = :shortCode and c.referrer is not null
            group by c.referrer
            order by count(c) desc, c.referrer
            """)
    List<ClickCount> countByReferrer(String shortCode, Limit limit);

    @NativeQuery("""
            select label, count(*) as total
            from (
                select cast(cast(extract(hour from clicked_at at time zone 'UTC') as integer) as varchar) as label
                from click_events
                where short_code = :shortCode
            ) as buckets
            group by label
            """)
    List<ClickCount> countByUtcHour(String shortCode);

    @NativeQuery("""
            select label, count(*) as total
            from (
                select substring(cast(clicked_at at time zone 'UTC' as varchar), 1, 10) as label
                from click_events
                where short_code = :shortCode
            ) as buckets
            group by label
            """)
    List<ClickCount> countByUtcDay(String shortCode);
}
