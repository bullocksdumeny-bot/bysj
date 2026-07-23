package com.campusworkflow.workflowruntime.application;

import com.campusworkflow.workflowdesign.dsl.*;
import com.campusworkflow.workflowruntime.api.SimulationRequests;
import com.campusworkflow.workflowruntime.api.SimulationViews;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.IntNode;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class SimulationService {
 private final RuntimeConditionEvaluator evaluator; private final ObjectMapper json;
 public SimulationService(RuntimeConditionEvaluator evaluator,ObjectMapper json){this.evaluator=evaluator;this.json=json;}
 public SimulationViews.Run run(SimulationRequests.Run request){
  ProcessDsl dsl=request.dsl(); Map<String,ProcessNode> nodes=new HashMap<>(); dsl.nodes().forEach(n->nodes.put(n.id(),n)); Map<String,Integer> nc=new LinkedHashMap<>(),ec=new LinkedHashMap<>(),bc=new LinkedHashMap<>(); List<String> visited=new ArrayList<>(),edges=new ArrayList<>(); List<SimulationViews.ConditionFact> facts=new ArrayList<>(); String current=dsl.nodes().stream().filter(n->n.type()==ProcessNodeType.START).map(ProcessNode::id).findFirst().orElse(null);
  if(current==null)return failure(visited,edges,facts,nc,ec,bc,"SIM_NO_START","No START node");
  for(int step=0;step<=dsl.nodes().size();step++){ProcessNode node=nodes.get(current);if(node==null)return failure(visited,edges,facts,nc,ec,bc,"SIM_NODE_NOT_FOUND",current);visited.add(current);nc.merge(current,1,Integer::sum);if(node.type()==ProcessNodeType.END)return result(visited,edges,facts,"COMPLETED",null,null,nc,ec,bc);if(node.type()==ProcessNodeType.APPROVAL||node.type()==ProcessNodeType.ACTION){String decision=request.decisions().get(node.id());if(decision==null)return failure(visited,edges,facts,nc,ec,bc,"SIM_DECISION_REQUIRED",node.id());if("REJECT".equals(decision))return result(visited,edges,facts,"REJECTED",null,null,nc,ec,bc);if("RETURN_FOR_MODIFICATION".equals(decision))return result(visited,edges,facts,"WAITING_RESUBMISSION",null,null,nc,ec,bc);}ProcessEdge selected=null,fallback=null;List<ProcessEdge> outgoing=dsl.safeEdges().stream().filter(e->e.sourceNodeId().equals(node.id())).toList();for(ProcessEdge e:outgoing){if(e.defaultBranch()){fallback=e;continue;}if(e.condition()!=null){ConditionEvaluation c=evaluator.evaluate(e.condition(),request.formData());facts.add(new SimulationViews.ConditionFact(e.id(),c.fieldKey(),c.actualValue(),c.comparisonValue(),c.operator(),c.result()));bc.merge(e.id(),1,Integer::sum);if(c.result()){selected=e;break;}}}if(selected==null)selected=fallback!=null?fallback:(outgoing.size()==1?outgoing.get(0):null);if(selected==null)return failure(visited,edges,facts,nc,ec,bc,"SIM_NO_ROUTE",node.id());edges.add(selected.id());ec.merge(selected.id(),1,Integer::sum);current=selected.targetNodeId();}
  return failure(visited,edges,facts,nc,ec,bc,"SIM_STEP_LIMIT","Automatic route exceeded node limit");
 }
 private SimulationViews.Run result(List<String>n,List<String>e,List<SimulationViews.ConditionFact>f,String s,String c,String m,Map<String,Integer>nc,Map<String,Integer>ec,Map<String,Integer>bc){return new SimulationViews.Run(List.copyOf(n),List.copyOf(e),List.copyOf(f),s,c,m,Map.copyOf(nc),Map.copyOf(ec),Map.copyOf(bc),Map.of(s,1));}
 private SimulationViews.Run failure(List<String>n,List<String>e,List<SimulationViews.ConditionFact>f,Map<String,Integer>nc,Map<String,Integer>ec,Map<String,Integer>bc,String c,String m){return result(n,e,f,"FAILED",c,m,nc,ec,bc);}
 public List<SimulationViews.BoundaryCase> boundaries(String fieldKey,JsonNode threshold){int t=threshold.asInt();return List.of(new SimulationViews.BoundaryCase("threshold-1",Map.of(fieldKey,IntNode.valueOf(t-1))),new SimulationViews.BoundaryCase("threshold",Map.of(fieldKey,threshold)),new SimulationViews.BoundaryCase("threshold+1",Map.of(fieldKey,IntNode.valueOf(t+1))),new SimulationViews.BoundaryCase("empty",Map.of(fieldKey,json.nullNode())),new SimulationViews.BoundaryCase("negative",Map.of(fieldKey,IntNode.valueOf(-1))),new SimulationViews.BoundaryCase("invalid-type",Map.of(fieldKey,json.getNodeFactory().textNode("invalid"))));}
}
