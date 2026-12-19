package com.der.kitchen.monitor.vo;

import com.der.kitchen.monitor.entity.MonitorRunLog;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MonitorRunLogVO {
    private Long id;
    private String triggerMode;
    private String status;
    private Integer detectedCount;
    private LocalDateTime startedTime;
    private LocalDateTime finishedTime;
    private String errorMessage;

    public static MonitorRunLogVO from(MonitorRunLog log) {
        MonitorRunLogVO vo = new MonitorRunLogVO();
        vo.setId(log.getId());
        vo.setTriggerMode(log.getTriggerMode());
        vo.setStatus(log.getStatus());
        vo.setDetectedCount(log.getDetectedCount());
        vo.setStartedTime(log.getStartedTime());
        vo.setFinishedTime(log.getFinishedTime());
        vo.setErrorMessage(log.getErrorMessage());
        return vo;
    }
}
