package com.campusworkflow.workflowdesign.validation;

import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.dsl.ProcessNodeType;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@Order(10)
public class GraphValidationRule implements ProcessValidationRule {
    @Override
    public List<ValidationIssue> validate(ProcessValidationContext context) {
        List<ValidationIssue> issues = new ArrayList<>();
        Map<String, ProcessNode> nodes = new LinkedHashMap<>();
        for (ProcessNode node : context.dsl().nodes()) {
            if (nodes.putIfAbsent(node.id(), node) != null) {
                add(issues, "GRAPH_DUPLICATE_NODE_ID", ValidationObjectType.NODE, node.id(),
                        "节点 ID 重复。", "为每个节点分配唯一且稳定的 ID。");
            }
        }

        List<ProcessNode> starts = nodes.values().stream().filter(n -> n.type() == ProcessNodeType.START).toList();
        List<ProcessNode> ends = nodes.values().stream().filter(n -> n.type() == ProcessNodeType.END).toList();
        if (starts.size() != 1) {
            add(issues, "GRAPH_INVALID_START_COUNT", ValidationObjectType.PROCESS, context.dsl().processKey(),
                    "流程必须且只能包含一个开始节点，当前为 " + starts.size() + " 个。", "保留一个 START 节点。");
        }
        if (ends.isEmpty()) {
            add(issues, "GRAPH_MISSING_END", ValidationObjectType.PROCESS, context.dsl().processKey(),
                    "流程至少需要一个结束节点。", "添加 END 节点并连接所有终止路径。");
        }

        Map<String, Set<String>> outgoing = new HashMap<>();
        Map<String, Set<String>> incoming = new HashMap<>();
        nodes.keySet().forEach(id -> {
            outgoing.put(id, new HashSet<>());
            incoming.put(id, new HashSet<>());
        });
        Set<String> edgeIds = new HashSet<>();
        Set<String> endpointPairs = new HashSet<>();
        for (ProcessEdge edge : context.dsl().safeEdges()) {
            if (!edgeIds.add(edge.id())) {
                add(issues, "GRAPH_DUPLICATE_EDGE_ID", ValidationObjectType.EDGE, edge.id(),
                        "连线 ID 重复。", "为连线分配唯一 ID。");
            }
            ProcessNode source = nodes.get(edge.sourceNodeId());
            ProcessNode target = nodes.get(edge.targetNodeId());
            if (source == null || target == null) {
                add(issues, "GRAPH_DANGLING_EDGE", ValidationObjectType.EDGE, edge.id(),
                        "连线引用了不存在的起点或终点。", "重新连接有效节点或删除该连线。");
                continue;
            }
            String pair = source.id() + "\u0000" + target.id();
            if (!endpointPairs.add(pair)) {
                add(issues, "GRAPH_DUPLICATE_EDGE", ValidationObjectType.EDGE, edge.id(),
                        "相同起点和终点之间存在重复连线。", "合并或删除重复连线。");
            }
            outgoing.get(source.id()).add(target.id());
            incoming.get(target.id()).add(source.id());
        }

        for (ProcessNode node : nodes.values()) {
            int in = incoming.get(node.id()).size();
            int out = outgoing.get(node.id()).size();
            if (in == 0 && out == 0) {
                add(issues, "GRAPH_ISOLATED_NODE", ValidationObjectType.NODE, node.id(),
                        "节点与流程图完全隔离。", "连接该节点或将其删除。");
            }
            boolean unreasonable = switch (node.type()) {
                case START -> in != 0 || out != 1;
                case END -> in < 1 || out != 0;
                case CONDITION -> out < 2;
                default -> out != 1;
            };
            if (unreasonable) {
                add(issues, "GRAPH_INVALID_NODE_EXIT", ValidationObjectType.NODE, node.id(),
                        node.type() + " 节点的入口或出口数量不合理。",
                        "START 仅一个出口，END 无出口，CONDITION 至少两个出口，其他节点仅一个出口。");
            }
        }

        if (starts.size() == 1) {
            Set<String> reachable = traverse(starts.get(0).id(), outgoing);
            nodes.keySet().stream().filter(id -> !reachable.contains(id)).forEach(id ->
                    add(issues, "GRAPH_UNREACHABLE_FROM_START", ValidationObjectType.NODE, id,
                            "节点无法从开始节点到达。", "补充从 START 可达的连线。"));
        }
        if (!ends.isEmpty()) {
            Set<String> canReachEnd = new HashSet<>();
            ends.forEach(end -> canReachEnd.addAll(traverse(end.id(), incoming)));
            nodes.keySet().stream().filter(id -> !canReachEnd.contains(id)).forEach(id ->
                    add(issues, "GRAPH_CANNOT_REACH_END", ValidationObjectType.NODE, id,
                            "节点无法到达任何结束节点。", "为该路径连接一个 END 节点。"));
        }
        if (hasCycle(nodes.keySet(), outgoing, incoming)) {
            add(issues, "GRAPH_DIRECTED_CYCLE", ValidationObjectType.PROCESS, context.dsl().processKey(),
                    "流程中存在有向环。", "删除回边；驳回和撤回应作为未来运行时操作。");
        }
        return issues;
    }

    private boolean hasCycle(Set<String> ids, Map<String, Set<String>> outgoing, Map<String, Set<String>> incoming) {
        Map<String, Integer> degree = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        ids.forEach(id -> {
            int value = incoming.get(id).size();
            degree.put(id, value);
            if (value == 0) queue.add(id);
        });
        int visited = 0;
        while (!queue.isEmpty()) {
            String current = queue.remove();
            visited++;
            for (String target : outgoing.get(current)) {
                int next = degree.compute(target, (id, value) -> value - 1);
                if (next == 0) queue.add(target);
            }
        }
        return visited != ids.size();
    }

    private Set<String> traverse(String start, Map<String, Set<String>> graph) {
        Set<String> visited = new HashSet<>();
        ArrayDeque<String> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (visited.add(current)) graph.getOrDefault(current, Set.of()).forEach(stack::push);
        }
        return visited;
    }

    private void add(List<ValidationIssue> issues, String code, ValidationObjectType type, String id,
                     String message, String suggestion) {
        issues.add(new ValidationIssue(code, ValidationSeverity.ERROR, type, id, message, suggestion));
    }
}
