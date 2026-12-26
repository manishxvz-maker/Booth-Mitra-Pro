package com.boothmitra.pro.survey;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class NeutralFormTest {
    private final NeutralForm.Prompt P=NeutralForm.Prompt.FACILITY_NEEDS;
    @Test public void initialAndRevisionImmutability(){
        NeutralForm f=NeutralForm.initial("A");ArrayList<Integer> list=new ArrayList<>(Arrays.asList(0,2));
        NeutralForm.Question q=new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,true,list);
        list.clear();NeutralForm next=new NeutralForm("A",2,Collections.singletonList(q));
        assertEquals(1,f.revision);assertEquals(2,next.revision);assertEquals(Arrays.asList(0,2),q.choices);
        assertEquals(2,f.questions.size());assertEquals(1,next.questions.size());
    }
    @Test public void requiredAndOptional(){
        NeutralForm f=NeutralForm.initial("B");Map<NeutralForm.Prompt,List<Integer>> m=new EnumMap<>(NeutralForm.Prompt.class);
        m.put(P,Arrays.asList(0,2));assertEquals(Arrays.asList(0,2),f.checkedAnswers(m).get(P));
        assertFalse(f.checkedAnswers(m).containsKey(NeutralForm.Prompt.MAINTENANCE));
    }
    @Test(expected=IllegalArgumentException.class)public void badWorkspace(){NeutralForm.initial("D");}
    @Test(expected=IllegalArgumentException.class)public void requiredMissing(){NeutralForm.initial("A").checkedAnswers(Collections.emptyMap());}
    @Test(expected=IllegalArgumentException.class)public void unknownQuestion(){NeutralForm.initial("A").checkedAnswers(Collections.singletonMap(NeutralForm.Prompt.WATER,Arrays.asList(0)));}
    @Test(expected=IllegalArgumentException.class)public void neutralCombination(){NeutralForm.initial("A").checkedAnswers(Collections.singletonMap(P,Arrays.asList(0,4)));}
    @Test(expected=IllegalArgumentException.class)public void duplicateChoices(){new NeutralForm.Question(P,NeutralForm.Kind.MULTIPLE,true,Arrays.asList(0,0));}
    @Test(expected=IllegalArgumentException.class)public void duplicateResponse(){NeutralForm.initial("A").checkedAnswers(Collections.singletonMap(P,Arrays.asList(0,0)));}
    @Test(expected=IllegalArgumentException.class)public void invalidChoice(){NeutralForm.initial("A").checkedAnswers(Collections.singletonMap(P,Arrays.asList(99)));}
    @Test(expected=IllegalArgumentException.class)public void singleMultiple(){new NeutralForm("C",1,Collections.singletonList(new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,true,Arrays.asList(0,2)))).checkedAnswers(Collections.singletonMap(P,Arrays.asList(0,2)));}
    @Test(expected=IllegalArgumentException.class)public void disabledChoice(){new NeutralForm("C",1,Collections.singletonList(new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,true,Arrays.asList(0,2)))).checkedAnswers(Collections.singletonMap(P,Arrays.asList(1)));}
    @Test(expected=IllegalArgumentException.class)public void optionalBlankResponse(){new NeutralForm("C",1,Collections.singletonList(new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,false,Arrays.asList(0,2)))).checkedAnswers(Collections.emptyMap());}
}
