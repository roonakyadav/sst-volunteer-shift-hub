package edu.sst.volunteershifthub.repository;

import jakarta.persistence.EntityManager;
import java.util.Map;
import java.util.function.Function;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class DatabasePages {
    private final EntityManager manager;

    public DatabasePages(EntityManager manager) { this.manager = manager; }

    public <T> Page<T> read(Pageable page, Function<Pageable, Page<T>> query, Class<T> type,
                            String from, Map<String, ?> parameters) {
        if (page.getOffset() <= Integer.MAX_VALUE) {
            return query.apply(page);
        }
        // JPA and HQL offsets are integers. PostgreSQL row_number() supports long positions.
        // Group before numbering so multiple matching tags still identify a single entity.
        var count = manager.createQuery("select count(distinct e.id) " + from, Long.class);
        parameters.forEach(count::setParameter);
        long total = count.getSingleResult();
        String ranked = "select e.id as id, row_number() over (order by e.id) as position "
                + from + " group by e.id";
        var content = manager.createQuery("select item from " + type.getSimpleName() + " item where item.id in "
                + "(select r.id from (" + ranked + ") r where r.position between :first and :last) order by item.id", type);
        parameters.forEach(content::setParameter);
        content.setParameter("first", page.getOffset() + 1);
        content.setParameter("last", page.getOffset() + page.getPageSize());
        return new PageImpl<>(content.getResultList(), page, total);
    }
}
