package com.nexloko.lkl.framework.mongodb.core;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

/**
 * MongoDB Query 构造器。
 *
 * <p>适合业务层快速拼接等值、模糊、范围、排序、分页条件。</p>
 */
public class MongoQueryBuilder {

    private final List<Criteria> criteriaList = new ArrayList<Criteria>();
    private final List<String> includeFields = new ArrayList<String>();
    private final List<String> excludeFields = new ArrayList<String>();
    private Sort sort;
    private Long skip;
    private Integer limit;

    private MongoQueryBuilder() {
    }

    public static MongoQueryBuilder builder() {
        return new MongoQueryBuilder();
    }

    public MongoQueryBuilder id(Object id) {
        return eq("_id", id);
    }

    public MongoQueryBuilder eq(String field, Object value) {
        if (hasText(field) && hasValue(value)) {
            criteriaList.add(Criteria.where(field).is(value));
        }
        return this;
    }

    public MongoQueryBuilder ne(String field, Object value) {
        if (hasText(field) && hasValue(value)) {
            criteriaList.add(Criteria.where(field).ne(value));
        }
        return this;
    }

    public MongoQueryBuilder in(String field, Collection<?> values) {
        if (hasText(field) && values != null && !values.isEmpty()) {
            criteriaList.add(Criteria.where(field).in(values));
        }
        return this;
    }

    public MongoQueryBuilder nin(String field, Collection<?> values) {
        if (hasText(field) && values != null && !values.isEmpty()) {
            criteriaList.add(Criteria.where(field).nin(values));
        }
        return this;
    }

    public MongoQueryBuilder exists(String field, boolean exists) {
        if (hasText(field)) {
            criteriaList.add(Criteria.where(field).exists(exists));
        }
        return this;
    }

    public MongoQueryBuilder regex(String field, String regex) {
        if (hasText(field) && hasText(regex)) {
            criteriaList.add(Criteria.where(field).regex(regex));
        }
        return this;
    }

    public MongoQueryBuilder like(String field, String keyword) {
        return like(field, keyword, true);
    }

    public MongoQueryBuilder like(String field, String keyword, boolean ignoreCase) {
        if (hasText(field) && hasText(keyword)) {
            String regex = ".*" + Pattern.quote(keyword.trim()) + ".*";
            if (ignoreCase) {
                criteriaList.add(Criteria.where(field).regex(regex, "i"));
            } else {
                criteriaList.add(Criteria.where(field).regex(regex));
            }
        }
        return this;
    }

    public MongoQueryBuilder gt(String field, Object value) {
        if (hasText(field) && value != null) {
            criteriaList.add(Criteria.where(field).gt(value));
        }
        return this;
    }

    public MongoQueryBuilder gte(String field, Object value) {
        if (hasText(field) && value != null) {
            criteriaList.add(Criteria.where(field).gte(value));
        }
        return this;
    }

    public MongoQueryBuilder lt(String field, Object value) {
        if (hasText(field) && value != null) {
            criteriaList.add(Criteria.where(field).lt(value));
        }
        return this;
    }

    public MongoQueryBuilder lte(String field, Object value) {
        if (hasText(field) && value != null) {
            criteriaList.add(Criteria.where(field).lte(value));
        }
        return this;
    }

    public MongoQueryBuilder between(String field, Object start, Object end) {
        if (!hasText(field)) {
            return this;
        }
        Criteria criteria = Criteria.where(field);
        boolean hasCondition = false;
        if (start != null) {
            criteria = criteria.gte(start);
            hasCondition = true;
        }
        if (end != null) {
            criteria = criteria.lte(end);
            hasCondition = true;
        }
        if (hasCondition) {
            criteriaList.add(criteria);
        }
        return this;
    }

    public MongoQueryBuilder betweenDate(String field, Date start, Date end) {
        return between(field, start, end);
    }

    public MongoQueryBuilder or(Criteria... criteriaArray) {
        if (criteriaArray != null && criteriaArray.length > 0) {
            criteriaList.add(new Criteria().orOperator(criteriaArray));
        }
        return this;
    }

    public MongoQueryBuilder and(Criteria criteria) {
        if (criteria != null) {
            criteriaList.add(criteria);
        }
        return this;
    }

    public MongoQueryBuilder sortAsc(String... fields) {
        appendSort(Sort.Direction.ASC, fields);
        return this;
    }

    public MongoQueryBuilder sortDesc(String... fields) {
        appendSort(Sort.Direction.DESC, fields);
        return this;
    }

    public MongoQueryBuilder page(int pageNo, int pageSize) {
        int safePageNo = Math.max(pageNo, 1);
        int safePageSize = Math.max(pageSize, 1);
        this.skip = (long) (safePageNo - 1) * safePageSize;
        this.limit = safePageSize;
        return this;
    }

    public MongoQueryBuilder limit(int limit) {
        if (limit > 0) {
            this.limit = limit;
        }
        return this;
    }

    public MongoQueryBuilder include(String... fields) {
        addFields(includeFields, fields);
        return this;
    }

    public MongoQueryBuilder exclude(String... fields) {
        addFields(excludeFields, fields);
        return this;
    }

    public Query build() {
        Query query = new Query();
        if (criteriaList.size() == 1) {
            query.addCriteria(criteriaList.get(0));
        } else if (criteriaList.size() > 1) {
            query.addCriteria(new Criteria().andOperator(criteriaList.toArray(new Criteria[0])));
        }
        if (sort != null) {
            query.with(sort);
        }
        if (skip != null && skip >= 0) {
            query.skip(skip);
        }
        if (limit != null && limit > 0) {
            query.limit(limit);
        }
        for (String field : includeFields) {
            query.fields().include(field);
        }
        for (String field : excludeFields) {
            query.fields().exclude(field);
        }
        return query;
    }

    private void appendSort(Sort.Direction direction, String... fields) {
        if (fields == null || fields.length == 0) {
            return;
        }
        List<String> validFields = new ArrayList<String>();
        for (String field : fields) {
            if (hasText(field)) {
                validFields.add(field);
            }
        }
        if (validFields.isEmpty()) {
            return;
        }
        Sort append = Sort.by(direction, validFields.toArray(new String[0]));
        this.sort = this.sort == null ? append : this.sort.and(append);
    }

    private static void addFields(List<String> target, String... fields) {
        if (fields == null || fields.length == 0) {
            return;
        }
        for (String field : fields) {
            if (hasText(field)) {
                target.add(field);
            }
        }
    }

    private static boolean hasValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof CharSequence) {
            return value.toString().trim().length() > 0;
        }
        return true;
    }

    private static boolean hasText(String value) {
        return value != null && value.trim().length() > 0;
    }
}
