package com.der.kitchen.monitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.der.kitchen.monitor.entity.MonitorEvent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface MonitorEventMapper extends BaseMapper<MonitorEvent> {
}
