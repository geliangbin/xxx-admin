package com.nexloko.lkl.framework.mongodb.core;

import org.springframework.data.mongodb.core.query.Update;

import java.util.Collection;
import java.util.Date;
import java.util.Map;

/**
 * MongoDB Update 构造器。
 *
 * <p>用于减少业务代码里反复 new Update().set(...) 的样板代码。</p>
 */
public class MongoUpdateBuilder {

    private final Update update = new Update();

    private MongoUpdateBuilder() {
    }

    public static MongoUpdateBuilder builder() {
        return new MongoUpdateBuilder();
    }

    public MongoUpdateBuilder set(String field, Object value) {
        if (hasText(field)) {
            update.set(field, value);
        }
        return this;
    }

    public MongoUpdateBuilder setIfNotNull(String field, Object value) {
        if (hasText(field) && value != null) {
            update.set(field, value);
        }
        return this;
    }

    public MongoUpdateBuilder setAll(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return this;
        }
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            set(entry.getKey(), entry.getValue());
        }
        return this;
    }

    public MongoUpdateBuilder setAllIgnoreNull(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return this;
        }
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            setIfNotNull(entry.getKey(), entry.getValue());
        }
        return this;
    }

    public MongoUpdateBuilder unset(String field) {
        if (hasText(field)) {
            update.unset(field);
        }
        return this;
    }

    public MongoUpdateBuilder inc(String field, Number number) {
        if (hasText(field) && number != null) {
            update.inc(field, number);
        }
        return this;
    }

    public MongoUpdateBuilder currentDate(String field) {
        if (hasText(field)) {
            update.currentDate(field);
        }
        return this;
    }

    public MongoUpdateBuilder setUpdateTime(String field) {
        if (hasText(field)) {
            update.set(field, new Date());
        }
        return this;
    }

    public MongoUpdateBuilder push(String field, Object value) {
        if (hasText(field) && value != null) {
            update.push(field, value);
        }
        return this;
    }

    public MongoUpdateBuilder pushEach(String field, Collection<?> values) {
        if (hasText(field) && values != null && !values.isEmpty()) {
            update.push(field).each(values.toArray());
        }
        return this;
    }

    public MongoUpdateBuilder addToSet(String field, Object value) {
        if (hasText(field) && value != null) {
            update.addToSet(field, value);
        }
        return this;
    }

    public MongoUpdateBuilder pull(String field, Object value) {
        if (hasText(field) && value != null) {
            update.pull(field, value);
        }
        return this;
    }

    public MongoUpdateBuilder rename(String oldField, String newField) {
        if (hasText(oldField) && hasText(newField)) {
            update.rename(oldField, newField);
        }
        return this;
    }

    public Update build() {
        return update;
    }

    private static boolean hasText(String value) {
        return value != null && value.trim().length() > 0;
    }
}
