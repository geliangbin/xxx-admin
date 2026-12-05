package com.nexloko.lkl.module.hotel.dal.mongo.bluetoothtestlog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.dal.dataobject.bluetoothtestlog.BluetoothTestLogDO;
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
public class BluetoothTestLogMongoRepository {

    @Resource
    private MongoTemplate mongoTemplate;

    public void insert(BluetoothTestLogDO logDO) {
        logDO.setCreateTime(LocalDateTime.now());
        mongoTemplate.insert(logDO);
    }

    public PageResult<BluetoothTestLogDO> selectPage(Long storeId, String deviceMac, 
            String contentStr, String executeResult, String operatorNickname, 
            LocalDateTime[] createTime) {
        
        Query query = new Query();
        
        if (storeId != null) {
            query.addCriteria(Criteria.where("storeId").is(storeId));
        }
        if (StrUtil.isNotBlank(deviceMac)) {
            query.addCriteria(Criteria.where("deviceMac").regex(deviceMac, "i"));
        }
        if (StrUtil.isNotBlank(contentStr)) {
            query.addCriteria(Criteria.where("testItemsJson").regex(contentStr, "i"));
        }
        if (StrUtil.isNotBlank(executeResult)) {
            query.addCriteria(Criteria.where("testItemsJson").regex(executeResult, "i"));
        }
        if (StrUtil.isNotBlank(operatorNickname)) {
            query.addCriteria(Criteria.where("operatorNickname").regex(operatorNickname, "i"));
        }
        if (createTime != null && createTime.length == 2) {
            query.addCriteria(Criteria.where("createTime").gte(createTime[0]).lte(createTime[1]));
        }

        long total = mongoTemplate.count(query, BluetoothTestLogDO.class);
        
        query.with(Sort.by(Sort.Order.desc("createTime")));
        query.skip(0).limit(1000);

        List<BluetoothTestLogDO> list = mongoTemplate.find(query, BluetoothTestLogDO.class);
        
        return new PageResult<>(list, total);
    }
}