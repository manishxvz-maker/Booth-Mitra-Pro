package com.boothmitra.pro.survey;

import java.util.*;

/** Configurable public-facility fixture; no open-text field or respondent identity. */
public final class NeutralForm {
    public enum Prompt {
        FACILITY_NEEDS("सार्वजनिक सुविधा में सुधार", "पीने का पानी", "साफ-सफाई", "शौचालय", "छाया/बैठने की व्यवस्था", "कोई सुझाव नहीं"),
        ACCESSIBILITY("सुगम्यता व्यवस्था", "रैंप", "प्रवेश रास्ता", "संकेतक", "व्यवस्था ठीक है", "पता नहीं"),
        SIGNAGE("सार्वजनिक सूचना/संकेतक", "स्पष्ट", "सुधार चाहिए", "उपलब्ध नहीं", "पता नहीं"),
        MAINTENANCE("सुविधा की स्थिति", "अच्छी", "सामान्य रखरखाव चाहिए", "सुधार चाहिए", "पता नहीं"),
        WATER("पानी की व्यवस्था", "उपलब्ध", "सुधार चाहिए", "उपलब्ध नहीं", "पता नहीं"),
        QUEUE_AREA("सार्वजनिक प्रतीक्षा स्थल", "बैठने की व्यवस्था", "छाया", "स्वच्छता", "व्यवस्था ठीक है", "पता नहीं");
        public final String label;
        private final List<String> options;
        Prompt(String label,String... labels){this.label=label;this.options=Collections.unmodifiableList(Arrays.asList(labels.clone()));}
        public List<String> options(){return options;}
    }
    public enum Kind { SINGLE, MULTIPLE }
    public static final class Question {
        public final Prompt prompt;
        public final Kind kind;
        public final boolean required;
        public final List<Integer> choices;
        public Question(Prompt prompt, Kind kind, boolean required,List<Integer> choices){
            if(prompt==null||kind==null||choices==null||choices.size()<2||choices.size()>prompt.options().size())
                throw new IllegalArgumentException("Invalid question");
            TreeSet<Integer> normalized=new TreeSet<>();
            for(Integer n:choices)if(n==null||n<0||n>=prompt.options().size()||!normalized.add(n))
                throw new IllegalArgumentException("Invalid/duplicate choice");
            this.prompt=prompt;this.kind=kind;this.required=required;
            this.choices=Collections.unmodifiableList(new ArrayList<>(normalized));
        }
    }
    public final String workspace;
    public final int revision;
    public final List<Question> questions;
    public NeutralForm(String workspace,int revision,List<Question> questions){
        checkWorkspace(workspace);
        if(revision<1||questions==null||questions.isEmpty()||questions.size()>Prompt.values().length)
            throw new IllegalArgumentException("Invalid revision");
        EnumSet<Prompt> prompts=EnumSet.noneOf(Prompt.class);
        for(Question q:questions)if(q==null||!prompts.add(q.prompt))throw new IllegalArgumentException("Duplicate question");
        this.workspace=workspace;this.revision=revision;
        this.questions=Collections.unmodifiableList(new ArrayList<>(questions));
    }
    public static void checkWorkspace(String id){
        if(!"A".equals(id)&&!"B".equals(id)&&!"C".equals(id))throw new IllegalArgumentException("Unknown fixture workspace");
    }
    public static NeutralForm initial(String workspace){
        return new NeutralForm(workspace,1,Arrays.asList(new Question(Prompt.FACILITY_NEEDS,Kind.MULTIPLE,true,Arrays.asList(0,1,2,3,4)),
                new Question(Prompt.MAINTENANCE,Kind.SINGLE,false,Arrays.asList(0,1,2,3))));
    }
    /** Validate a response against precisely the immutable revision. Unanswered optional questions are omitted. */
    public Map<Prompt,List<Integer>> checkedAnswers(Map<Prompt,? extends Collection<Integer>> input){
        if(input==null)throw new IllegalArgumentException("Missing answers");
        for(Prompt k:input.keySet())if(k==null||!contains(k))throw new IllegalArgumentException("Unknown question");
        EnumMap<Prompt,List<Integer>> result=new EnumMap<>(Prompt.class);
        for(Question q:questions){
            Collection<Integer> got=input.get(q.prompt);
            if(got==null||got.isEmpty()){if(q.required)throw new IllegalArgumentException("उत्तर आवश्यक: "+q.prompt.label);continue;}
            if(got.size()>q.choices.size()||(q.kind==Kind.SINGLE&&got.size()!=1))throw new IllegalArgumentException("गलत विकल्प संख्या");
            TreeSet<Integer> sorted=new TreeSet<>();
            for(Integer n:got)if(n==null||!q.choices.contains(n)||!sorted.add(n))throw new IllegalArgumentException("अमान्य विकल्प");
            // Do not combine an explicitly neutral no-answer/no-issue alternative with substantive choices.
            if(sorted.size()>1)for(int n:sorted){
                String label=q.prompt.options().get(n);
                if("कोई सुझाव नहीं".equals(label)||"व्यवस्था ठीक है".equals(label)||"पता नहीं".equals(label))
                    throw new IllegalArgumentException("‘कोई सुझाव नहीं’, ‘व्यवस्था ठीक है’ या ‘पता नहीं’ अलग चुनें");
            }
            result.put(q.prompt,Collections.unmodifiableList(new ArrayList<>(sorted)));
        }
        if(result.isEmpty())throw new IllegalArgumentException("कम से कम एक विकल्प चुनें");
        return Collections.unmodifiableMap(result);
    }
    private boolean contains(Prompt p){for(Question q:questions)if(q.prompt==p)return true;return false;}
}
