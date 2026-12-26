package com.boothmitra.pro.survey;

import android.content.Context;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** A narrow presentation boundary; delegates to the unchanged local fixture store. */
public final class NeutralSurveyUiAccess implements AutoCloseable {
    private final NeutralSurveyStore store;
    public NeutralSurveyUiAccess(Context context){store=new NeutralSurveyStore(context);}
    public NeutralForm open(String workspace){return store.open(workspace);}
    public NeutralForm load(String workspace,int revision){return store.load(workspace,revision);}
    public int latest(String workspace){return store.latest(workspace);}
    public NeutralForm saveRevision(String workspace,int expected,List<NeutralForm.Question> questions,boolean allowed){return store.saveRevision(workspace,expected,questions,allowed);}
    public void saveResponse(NeutralForm pinned,Map<NeutralForm.Prompt,? extends Collection<Integer>> input,boolean allowed){store.saveResponse(pinned,input,allowed);}
    public long queueAggregatePreview(String workspace,int revision,boolean allowed){return store.queueAggregatePreview(workspace,revision,allowed);}
    public String totals(NeutralForm form){return store.totals(form);}
    @Override public void close(){store.close();}
}
