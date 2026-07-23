package com.campusworkflow.workflowdesign.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusworkflow.form.domain.FormVersion;
import com.campusworkflow.form.infrastructure.FormVersionMapper;
import com.campusworkflow.form.schema.FormSchema;
import com.campusworkflow.form.application.FormSchemaCodec;
import com.campusworkflow.workflowdesign.api.WorkflowViews;
import com.campusworkflow.workflowdesign.domain.ProcessVersion;
import com.campusworkflow.workflowdesign.dsl.ProcessDsl;
import com.campusworkflow.workflowdesign.dsl.ProcessEdge;
import com.campusworkflow.workflowdesign.dsl.ProcessNode;
import com.campusworkflow.workflowdesign.infrastructure.ProcessVersionMapper;
import com.campusworkflow.workflowruntime.domain.ProcessInstance;
import com.campusworkflow.workflowruntime.infrastructure.ProcessInstanceMapper;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class WorkflowDiffService {
    private final ProcessVersionMapper versions; private final ProcessDslCodec codec;
    private final FormVersionMapper forms; private final FormSchemaCodec formCodec; private final ProcessInstanceMapper instances;
    public WorkflowDiffService(ProcessVersionMapper versions, ProcessDslCodec codec, FormVersionMapper forms, FormSchemaCodec formCodec, ProcessInstanceMapper instances){this.versions=versions;this.codec=codec;this.forms=forms;this.formCodec=formCodec;this.instances=instances;}
    public WorkflowViews.Diff diff(Long fromId, Long toId){
        ProcessVersion from=versions.selectById(fromId), to=versions.selectById(toId); if(from==null||to==null) throw new IllegalArgumentException("Process version not found");
        ProcessDsl a=codec.read(from.getDslJson()), b=codec.read(to.getDslJson()); List<WorkflowViews.DiffItem> items=new ArrayList<>();
        Map<String,ProcessNode> an=nodes(a.nodes()), bn=nodes(b.nodes());
        bn.forEach((id,n)->{if(!an.containsKey(id)) items.add(item("NODE",id,"ADDED",null,n.toString(),"INFO")); else { ProcessNode old=an.get(id); if(!old.equals(n)) { if(!Objects.equals(old.assigneeRule(),n.assigneeRule())) items.add(item("ASSIGNEE",id,"CHANGED",String.valueOf(old.assigneeRule()),String.valueOf(n.assigneeRule()),"WARNING")); if(!Objects.equals(old.timeLimitMinutes(),n.timeLimitMinutes())) items.add(item("TIME_LIMIT",id,"CHANGED",String.valueOf(old.timeLimitMinutes()),String.valueOf(n.timeLimitMinutes()),"WARNING")); items.add(item("NODE",id,"CHANGED",old.toString(),n.toString(),"WARNING")); } }});
        an.keySet().stream().filter(id->!bn.containsKey(id)).forEach(id->items.add(item("NODE",id,"REMOVED",an.get(id).toString(),null,"ERROR")));
        Set<String> ae=edges(a.safeEdges()), be=edges(b.safeEdges()); be.stream().filter(e->!ae.contains(e)).forEach(e->items.add(item("EDGE",e,"ADDED",null,e,"INFO"))); ae.stream().filter(e->!be.contains(e)).forEach(e->items.add(item("EDGE",e,"REMOVED",e,null,"WARNING")));
        Map<String,String> ac=conditionEdges(a.safeEdges()), bc=conditionEdges(b.safeEdges()); bc.keySet().stream().filter(ac::containsKey).filter(k->!Objects.equals(ac.get(k),bc.get(k))).forEach(k->items.add(item("CONDITION",k,"SEMANTIC_CHANGED",ac.get(k),bc.get(k),"WARNING")));
        compareFields(from.getFormVersionId(),to.getFormVersionId(),a,b,items);
        long oldInstances=instances.selectCount(new LambdaQueryWrapper<ProcessInstance>().eq(ProcessInstance::getProcessVersionId,fromId));
        List<WorkflowViews.ImpactItem> impacts=new ArrayList<>(); impacts.add(new WorkflowViews.ImpactItem("INFO","PROCESS_VERSION",String.valueOf(fromId),"运行实例使用旧版本数量: "+oldInstances));
        items.stream().filter(i->"ERROR".equals(i.severity())&&"FIELD".equals(i.category())).forEach(i->impacts.add(new WorkflowViews.ImpactItem("ERROR","CONDITION",i.objectId(),"条件引用了已删除或变更字段，必须先修复")));
        impacts.add(new WorkflowViews.ImpactItem("INFO","TEST_CASE","*","历史测试用例需重新执行以确认路线影响"));
        return new WorkflowViews.Diff("v"+from.getVersionNo(),"v"+to.getVersionNo(),items,impacts);
    }
    private void compareFields(Long af,Long bf,ProcessDsl a,ProcessDsl b,List<WorkflowViews.DiffItem> out){
        FormVersion av=forms.selectById(af), bv=forms.selectById(bf); if(av==null||bv==null)return; FormSchema as=formCodec.read(av.getSchemaJson()); FormSchema bs=formCodec.read(bv.getSchemaJson());
        Map<String,String> oldF=new HashMap<>(), newF=new HashMap<>(); as.fields().forEach(f->oldF.put(f.stableKey(),f.type().name())); bs.fields().forEach(f->newF.put(f.stableKey(),f.type().name()));
        newF.forEach((k,v)->{if(!oldF.containsKey(k))out.add(item("FIELD",k,"ADDED",null,v,"INFO"));else if(!oldF.get(k).equals(v))out.add(item("FIELD",k,"TYPE_CHANGED",oldF.get(k),v,"ERROR"));}); oldF.keySet().stream().filter(k->!newF.containsKey(k)).forEach(k->{String sev=references(b,k)?"ERROR":"WARNING";out.add(item("FIELD",k,"REMOVED",oldF.get(k),null,sev));});
    }
    private boolean references(ProcessDsl dsl,String key){return dsl.safeEdges().stream().anyMatch(e->e.condition()!=null&&key.equals(e.condition().fieldKey()));}
    private Map<String,ProcessNode> nodes(List<ProcessNode> ns){Map<String,ProcessNode> m=new HashMap<>();ns.forEach(n->m.put(n.id(),n));return m;}
    private Set<String> edges(List<ProcessEdge> es){Set<String>s=new HashSet<>();es.forEach(e->s.add(e.sourceNodeId()+"->"+e.targetNodeId()+":"+String.valueOf(e.condition())+":"+e.defaultBranch()));return s;}
    private Map<String,String> conditionEdges(List<ProcessEdge> es){Map<String,String>m=new HashMap<>();es.forEach(e->m.put(e.sourceNodeId()+"->"+e.targetNodeId(),String.valueOf(e.condition())));return m;}
    private WorkflowViews.DiffItem item(String c,String id,String change,String before,String after,String severity){return new WorkflowViews.DiffItem(c,id,change,before,after,severity);}
}
