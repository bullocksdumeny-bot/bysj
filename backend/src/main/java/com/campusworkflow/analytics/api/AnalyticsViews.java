package com.campusworkflow.analytics.api;
import java.math.BigDecimal; import java.util.List; import java.util.Map;
public record AnalyticsViews(long applicationCount,long completedCount,long rejectedCount,long withdrawnCount,BigDecimal completionRate,BigDecimal rejectionRate,BigDecimal withdrawalRate,BigDecimal averageTotalHours,BigDecimal timeoutRate,long returnCount,List<NodeMetric> nodes,Map<String,Integer> backlogByAssignee,List<String> bottlenecks,List<String> frequentReturnFields,String methodology){public record NodeMetric(String nodeId,long taskCount,BigDecimal averageWaitHours,BigDecimal averageHandleHours,long timeoutCount){}
}
