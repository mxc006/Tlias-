package com.tianming.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.tianming.mapper.EmpExprMapper;
import com.tianming.mapper.EmpMapper;
import com.tianming.pojo.*;
import com.tianming.service.EmpLogService;
import com.tianming.service.EmpService;
import com.tianming.utils.JwtUtils;
import com.tianming.utils.RedisCacheUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class EmpServiceImpl implements EmpService {

    @Autowired
    private EmpMapper empMapper;
    @Autowired
    private EmpExprMapper empExprMapper;
    @Autowired
    private EmpLogService empLogService;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private RedisCacheUtils redisCacheUtils;   // 注入工具类
    @Autowired
    private  ObjectMapper objectMapper;

  /*  ---------------------原始分页--------------------------
  @Override
    public PageResult<Emp> page(Integer page, Integer pageSize) {
        //调用Mapper查询总记录数
        long total = empMapper.count();
        //调用Mapper查询当前页数据
        List<Emp> rows = empMapper.list((page-1)*pageSize,pageSize);
        //封装PageResult对象并返回
        return new PageResult<Emp>(total,rows);
    }*/

    @Override
    public PageResult<Emp> page(EmpQueryParam empqueryparam) {
        // 使用工具类生成Key
        String key = redisCacheUtils.buildEmpPageKey(empqueryparam);
        // 2. 先查Redis缓存
        try {
            String cachedData = stringRedisTemplate.opsForValue().get(key);
            if (StringUtils.hasText(cachedData)) {
                log.info("✅ 命中员工分页缓存，key: {}", key);
                // 将JSON字符串反序列化为PageResult对象（处理泛型）
                return objectMapper.readValue(cachedData, new TypeReference<PageResult<Emp>>() {});
            }
        } catch (Exception e) {
            // 缓存解析失败不影响主流程，继续查数据库
            log.warn("⚠️ 员工分页缓存解析失败，继续查数据库: {}", e.getMessage());
        }

        //1.设置分页参数
        PageHelper.startPage(empqueryparam.getPage(),empqueryparam.getPageSize());
        //2.查询当前页数据
        List<Emp> empList = empMapper.list(empqueryparam);
        //3.封装PageResult对象并返回
        Page<Emp> p=(Page<Emp>) empList;
        PageResult<Emp> result = new PageResult<>(p.getTotal(), p.getResult());
        // 4. 将查询结果写入Redis缓存（5分钟过期）
        try {
            String json = objectMapper.writeValueAsString(result);
            stringRedisTemplate.opsForValue().set(key, json, 5, TimeUnit.MINUTES);
            log.info("📝 写入员工分页缓存，key: {}，数据量: {}条", key, p.getResult().size());
        } catch (Exception e) {
            // 缓存写入失败不影响主流程，只记录日志
            log.warn("⚠️ 员工分页缓存写入失败: {}", e.getMessage());
        }
        return result;

    }

    @Transactional
    @Override
    public void insert(Emp emp) {
        try {
            //保存员工基本信息
            emp.setCreateTime(LocalDateTime.now());
            emp.setUpdateTime(LocalDateTime.now());
            empMapper.insert(emp);
            //保存工作经历信息
            Integer empId = emp.getId();
            List<EmpExpr> exprList = emp.getExprList();
            if(!CollectionUtils.isEmpty(exprList)){
                exprList.forEach(empExpr -> empExpr.setEmpId(empId));
                empExprMapper.insert(exprList);
            }
        }finally {
            //保存员工日志
            EmpLog emplog = new EmpLog(null,LocalDateTime.now(),"新增员工："+emp);
            empLogService.insertLog(emplog);
        }
        //  清除所有员工缓存
        redisCacheUtils.clearEmpCache();
        log.info("🗑️ 新增员工后清除所有员工缓存");

    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(List<Integer> ids) {

        //1.删除员工基本信息
        empMapper.deleteByIds(ids);
        //2.删除员工工作经历信息
        empExprMapper.deleteByEmpIds(ids);

        // 3. 清除所有员工缓存
        redisCacheUtils.clearEmpCache();
        log.info("🗑️ 删除员工后清除所有员工缓存");
    }

    @Override
    public Emp getInfo(Integer id) {
        return empMapper.getInfo(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(Emp emp) {
        //1.修改员工基本信息
        emp.setUpdateTime(LocalDateTime.now());
        empMapper.update(emp);
        //2.修改员工工作经历信息
        //2.1 删除员工工作经历信息
        empExprMapper.deleteByEmpIds(Arrays.asList(emp.getId()));
        //2.2 保存员工工作经历信息
        List<EmpExpr> exprList = emp.getExprList();
        if (!CollectionUtils.isEmpty(exprList)) {
            //遍历集合获取，为empId赋值
            exprList.forEach(empExpr -> {
                empExpr.setEmpId(emp.getId());
            });
            empExprMapper.insert(exprList);
        }
        // 3. 清除所有员工缓存
        redisCacheUtils.clearEmpCache();
        log.info("🗑️ 修改员工后清除所有员工缓存");
    }


    @Override
    public List<Emp> masterlist() {
        return empMapper.masterlist();

    }

    @Override
    public LoginInfo login(Emp emp) {
        //1.根据用户名查询员工信息
        Emp e = empMapper.getByUsernameAndPassword(emp.getUsername(), emp.getPassword());
        //2.判断员工是否存在
        if(e != null) {
            log.info("员工登录成功：{}", e);
            //生成令牌
            Map<String, Object> claims = new HashMap<>();
            claims.put("id", e.getId());
            claims.put("username", e.getUsername());
            String jwt = JwtUtils.generateToken(claims);

            return new LoginInfo(e.getId(), e.getUsername(), e.getName(), jwt);
        }
        return null;
    }
}
