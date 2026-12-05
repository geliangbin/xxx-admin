package com.nexloko.lkl.module.openapi.service.openapilog;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.dal.mongo.dataobject.OpenApiLogDO;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OpenApiLogServiceImpl implements OpenApiLogService {

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public OpenApiLogDO getLog(String id) {
        return mongoTemplate.findById(id, OpenApiLogDO.class);
    }

    @Override
    public PageResult<OpenApiLogDO> getLogPage(Long storeId, String appId, String interfacePath, Integer resultCode, LocalDateTime startTime, LocalDateTime endTime, Integer pageNo, Integer pageSize) {
        Query query = new Query();
        
        if (storeId != null) {
            query.addCriteria(Criteria.where("storeId").is(storeId));
        }
        if (appId != null && !appId.isEmpty()) {
            query.addCriteria(Criteria.where("appId").is(appId));
        }
        if (interfacePath != null && !interfacePath.isEmpty()) {
            query.addCriteria(Criteria.where("interfacePath").regex(interfacePath));
        }
        if (resultCode != null) {
            query.addCriteria(Criteria.where("resultCode").is(resultCode));
        }
        if (startTime != null && endTime != null) {
            query.addCriteria(Criteria.where("createTime").gte(startTime).lte(endTime));
        }
        
        long total = mongoTemplate.count(query, OpenApiLogDO.class);
        
        query.with(Sort.by(Sort.Direction.DESC, "createTime"));
        query.skip((pageNo - 1) * pageSize).limit(pageSize);
        
        List<OpenApiLogDO> list = mongoTemplate.find(query, OpenApiLogDO.class);
        
        return new PageResult<>(list, total);
    }

    @Override
    public void saveLog(OpenApiLogDO log) {
        log.setCreateTime(LocalDateTime.now());
        mongoTemplate.save(log);
    }

}