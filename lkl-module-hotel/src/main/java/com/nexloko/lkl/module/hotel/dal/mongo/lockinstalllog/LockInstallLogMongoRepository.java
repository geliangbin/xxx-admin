package com.nexloko.lkl.module.hotel.dal.mongo.lockinstalllog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog.LockInstallLogDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@Repository
@Slf4j
public class LockInstallLogMongoRepository {

    @Resource
    private MongoTemplate mongoTemplate;

    public void insert(LockInstallLogDO logDO) {
        logDO.setCreateTime(LocalDateTime.now());
        mongoTemplate.insert(logDO);
    }

    public PageResult<LockInstallLogDO> selectPage(Long storeId, String deviceMac,
            String tabType, String testItem, String testResult, String operatorNickname,
            LocalDateTime[] createTime) {

        Query query = new Query();

        if (storeId != null) {
            query.addCriteria(Criteria.where("storeId").is(storeId));
        }
        if (StrUtil.isNotBlank(deviceMac)) {
            query.addCriteria(Criteria.where("deviceMac").regex(deviceMac, "i"));
        }
        if (StrUtil.isNotBlank(tabType)) {
            query.addCriteria(Criteria.where("tabType").is(tabType));
        }
        if (StrUtil.isNotBlank(testItem)) {
            query.addCriteria(Criteria.where("testItem").regex(testItem, "i"));
        }
        if (StrUtil.isNotBlank(testResult)) {
            query.addCriteria(Criteria.where("testResult").is(testResult));
        }
        if (StrUtil.isNotBlank(operatorNickname)) {
            query.addCriteria(Criteria.where("operatorNickname").regex(operatorNickname, "i"));
        }
        if (createTime != null && createTime.length == 2) {
            query.addCriteria(Criteria.where("testTime").gte(createTime[0]).lte(createTime[1]));
        }

        long total = mongoTemplate.count(query, LockInstallLogDO.class);

        query.with(Sort.by(Sort.Order.desc("_id")));
        query.skip(0).limit(1000);

        List<LockInstallLogDO> list = mongoTemplate.find(query, LockInstallLogDO.class);

        return new PageResult<>(list, total);
    }
}