package com.tianming.service.impl;

import com.alibaba.fastjson.JSON;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tianming.mapper.DeptMapper;
import com.tianming.pojo.Dept;
import com.tianming.service.DeptService;
import com.tianming.utils.RedisCacheUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class DeptServiceImpl implements DeptService {

    @Autowired
    private DeptMapper deptMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisCacheUtils redisCacheUtils;        // Redis缓存工具类

    @Autowired
    private  ObjectMapper objectMapper;


    @Override
    public List<Dept> findAll() {
        /** 缓存策略：
         * 1. 使用固定Key：dept:list
         * 2. 先查Redis，命中则直接返回
         * 3. 未命中则查数据库，将结果存入Redis并设置1小时过期*/
        String key = "dept:list";
        // 1. 先查Redis缓存
        try {
            String cachedData = stringRedisTemplate.opsForValue().get(key);
            if (StringUtils.hasText(cachedData)) {
                log.info("✅ 命中部门列表缓存，key: {}", key);
                // 将JSON字符串反序列化为List对象（处理泛型）
                return objectMapper.readValue(cachedData,
                        new com.fasterxml.jackson.core.type.TypeReference<List<Dept>>() {});
            }
        } catch (Exception e) {
            // 缓存解析失败不影响主流程，继续查数据库
            log.warn("⚠️ 部门列表缓存解析失败，继续查数据库: {}", e.getMessage());
        }
        // 2. 缓存未命中，查询数据库
        log.info("📊 缓存未命中，查询数据库部门列表");
        List<Dept> deptList = deptMapper.findAll();

        // 3. 将查询结果写入Redis缓存（1小时过期）
        if (deptList != null && !deptList.isEmpty()) {
            try {
                String json = objectMapper.writeValueAsString(deptList);
                stringRedisTemplate.opsForValue().set(key, json, 1, TimeUnit.HOURS);
                log.info("📝 写入部门列表缓存，key: {}，数据量: {}条", key, deptList.size());
            } catch (Exception e) {
                log.warn("⚠️ 部门列表缓存写入失败: {}", e.getMessage());
            }
        }

        return deptList;
    }

    @Override
    public void delete(Integer id) {
        deptMapper.delete(id);
        stringRedisTemplate.delete("dept:"+id);
        //  清除相关缓存
        redisCacheUtils.clearDeptCache();   // 清除所有部门缓存
        redisCacheUtils.clearEmpCache();    // 清除所有员工缓存
        log.info("🗑️ 删除部门后清除部门缓存和员工缓存");
    }

    @Override
    public void add(Dept dept) {
        dept.setCreateTime(LocalDateTime.now());
        dept.setUpdateTime(LocalDateTime.now());
        deptMapper.add(dept);
        // 清除相关缓存
        redisCacheUtils.clearDeptCache();   // 清除部门列表缓存
        redisCacheUtils.clearEmpCache();    // 清除所有员工缓存（部门变了，员工列表里的部门名可能变）
        log.info("🗑️ 新增部门后清除部门缓存和员工缓存");
    }

    @Override
    public Dept get(Integer id) {
        // 使用工具类生成缓存Key
        String key = redisCacheUtils.buildDeptDetailKey(id);

        // 1. 先查Redis缓存
        try {
            String cachedData = stringRedisTemplate.opsForValue().get(key);
            if (StringUtils.hasText(cachedData)) {
                log.info("✅ 命中部门详情缓存，key: {}", key);
                return objectMapper.readValue(cachedData, Dept.class);
            }
        } catch (Exception e) {
            log.warn("⚠️ 部门详情缓存解析失败，继续查数据库: {}", e.getMessage());
        }

        // 2. 缓存未命中，查询数据库
        log.info("📊 缓存未命中，查询数据库部门详情，id: {}", id);
        Dept dept = deptMapper.getById(id);

        // 3. 将查询结果写入Redis缓存（1小时过期）
        if (dept != null) {
            try {
                String json = objectMapper.writeValueAsString(dept);
                stringRedisTemplate.opsForValue().set(key, json, 1, TimeUnit.HOURS);
                log.info("📝 写入部门详情缓存，key: {}，部门: {}", key, dept.getName());
            } catch (Exception e) {
                log.warn("⚠️ 部门详情缓存写入失败: {}", e.getMessage());
            }
        }

        return dept;
    }

    @Override
    public void update(Dept dept) {
        dept.setUpdateTime(LocalDateTime.now());
        deptMapper.update(dept);
        stringRedisTemplate.delete("dept:"+dept.getId());
        // 清除相关缓存
        redisCacheUtils.clearDeptCache();   // 清除所有部门缓存（包括列表和详情）
        redisCacheUtils.clearEmpCache();    // 清除所有员工缓存（部门名变了）
        log.info("🗑️ 修改部门后清除部门缓存和员工缓存");
    }

}
