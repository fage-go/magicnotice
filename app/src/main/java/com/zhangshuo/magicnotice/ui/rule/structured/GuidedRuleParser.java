package com.zhangshuo.magicnotice.ui.rule.structured;

import java.util.*;
import java.util.regex.*;
import static com.zhangshuo.magicnotice.ui.rule.structured.RuleIntent.*;

/** Only accepts fully consumed, supported expressions; this private build does not use a fallible model. */
public final class GuidedRuleParser {
    private GuidedRuleParser() {}
    private static final Pattern EXPLICIT_ALL=Pattern.compile("(?:所有|任何|任意)(?:App|APP|应用|软件)(?:的)?(?:通知|消息|提醒)?|(?:不限|不限定)(?:App|APP|应用|软件)|不管哪个应用");
    private static final String NAME="([\\p{L}\\p{N}][\\p{L}\\p{N} ._+·-]{0,39}?)";
    private static final Pattern NAMED_A=Pattern.compile("(?:只匹配|仅限|只限)?(?:(?:收到|接到)\\s*)"+NAME+"\\s*(?:的)?(?:通知|消息|提醒)");
    private static final Pattern NAMED_B=Pattern.compile("(?:只匹配|仅限|只限)?"+NAME+"\\s*(?:(?:一?来|一?发来|发|收到|有|推送)(?:通知|消息|提醒)|的(?:通知|消息|提醒))");
    private static final Pattern NAMED_EX=Pattern.compile("(?:排除|除了)"+NAME+"\\s*(?:发来的|的)?(?:通知|消息|提醒)");
    private static final Pattern APP_UNCLEAR=Pattern.compile("所有|所有应用|任意|不限|不限定|不管|无论|其他|某个|某些|只要|只有|只限|排除|除了|不是|不要|没|要|别|和|或|且|与|也|的|所有|屏|正文|标题|来电|工作日|周末|星期|通知|消息|发送|都");
    private static final Pattern TEXT=Pattern.compile("(标题|正文|内容|通知(?:内容)?|消息(?:内容)?)(?:里|中)?\\s*(开头是|结尾是|末尾是|不包含|不含有|不含|没有|排除|包含|含有|带有|出现|有)\\s*(.+)");
    private static final Pattern VALUE=Pattern.compile("[\\p{L}\\p{N}_ -]{1,48}");
    private static final Pattern UNSAFE_VALUE=Pattern.compile("或者|或是|或|而且|但是|不过|另外|也要|还要|再发|才|然后|并且|同时|不含|没有|包含|就|则|发短信|发给|转发|删除|并发|来源|标题|正文|锁屏|解锁|横屏|横着|竖屏|竖着|几点|点到|周末|只在|只限|仅在|[bB]luetooth|[0-9一二三四五六七八九十两]+点(?:前|后|到|至)");
    private static final Pattern PAIR_STATE=Pattern.compile("(?:手机|屏幕|设备)?\\s*(没解锁|没有解锁|没解开(?:屏锁)?|尚未解锁|还没解锁|未解锁|尚未完成解锁|没有锁屏|还没锁屏|没锁屏|不锁屏)(?:的时候|时|状态下)?");
    private static final Pattern LOCKED=Pattern.compile("(?:手机|屏幕|设备)?\\s*(锁屏|屏幕锁定|处于锁屏状态|锁着屏幕)(?:的时候|时|状态下)?");
    private static final Pattern UNLOCKED=Pattern.compile("(?:手机|屏幕|设备)?\\s*(解锁|已解锁|已经解锁|处于解锁状态)(?:的时候|时|状态下)?");
    private static final Pattern PORTRAIT=Pattern.compile("(?:手机|屏幕|设备)?\\s*(横屏|横着拿手机|横着用|竖屏|竖着拿手机|竖着用)(?:的时候|时|状态下)?");
    private static final Pattern SITUATION=Pattern.compile("(?:收到(?:一条|新的)?(?:通知|消息|提醒)|有(?:新)?(?:通知|消息|提醒)|通知(?:一)?来)");
    private static final String[] IF_JOIN={"并且","而且","同时","且","，",",","；",";"};
    private static final String[] THEN_JOIN={"就","则","才","，",",","；",";"};
    private static final String[] ACTION_JOIN={"，然后",",然后","，再",",再","，并且",",并且","，同时",",同时","然后","并且","同时","，",",","；",";","再"};
    private static final Pattern VIBRATE=Pattern.compile("(?:(?:让)?(?:手机|设备)\\s*)?(?:振动|震动|震|振)(?:\\s*([一二两三四五六七八九十]|[1-9][0-9]?)\\s*(?:次|下|回))?");
    private static final Pattern OPEN=Pattern.compile("(?:自动\\s*|立即\\s*|直接\\s*|帮我\\s*)*(?:打开|点开)(?:这(?:一)?条(?:消息|通知|提醒)|这则(?:消息|通知|提醒)|(?:消息|通知|提醒))?");
    private static final Pattern COPY=Pattern.compile("(?:自动|直接|帮我)?(?:复制|拷贝)(?:这条)?(?:通知|消息)?(?:的)?正文");
    private static final Pattern SPEAK=Pattern.compile("(?:语音)?(?:播报|朗读|念|读|念出|读出)(?:这条)?(?:通知|消息)?(?:的)?(标题和正文|标题与正文|标题和内容|标题|正文|内容)");
    private static final Pattern BARRAGE=Pattern.compile("弹幕|显示弹幕|用弹幕(?:展示|显示|提醒)|发条弹幕|弹幕提醒");
    private static final Pattern OUT_OF_SCOPE=Pattern.compile("或者|或是|要么|否则|若不|除了.*之外|发短信|短信发送|转发|发给|私信|Webhook|删除|延时|半小时|来电|耳机|蓝牙|周末|工作日", Pattern.CASE_INSENSITIVE);

    public static final class Rejected extends Exception {
        public Rejected(String reason) { super(reason); }
    }

    public static final class Draft {
        public final RuleIntent intent;
        public final boolean confirmLocked;
        public final String lockEvidence;
        Draft(RuleIntent i, boolean ask, String evidence) {
            intent=i; confirmLocked=ask; lockEvidence=evidence;
        }
        /** Even though a partially recognized Draft can be displayed, it has no fillable intent. */
        public RuleIntent complete(Boolean answer) {
            if (confirmLocked && answer==null) return null;
            return new RuleIntent(Kind.READY,intent.scope,Relation.ALL,intent.appNames,intent.textGroups,
                    intent.portrait,confirmLocked?answer:intent.locked,intent.actions,intent.vibrations);
        }
    }

    public static Draft parse(String source) throws Rejected {
        String input=source.trim().replaceFirst("[。！!？?]$", "").trim();
        if(input.isEmpty()||input.length()>350)throw new Rejected("请写一条完整的条件和动作。");
        String outside=mask(input);
        if(OUT_OF_SCOPE.matcher(outside).find())throw new Rejected("这句话含有暂不支持的条件、分支或动作，不能只生成其中一部分。");
        List<Draft> valid=new ArrayList<>();
        for(int i=0;i<outside.length();i++) {
            String join=at(outside,i,THEN_JOIN);
            if(join==null)continue;
            String left=input.substring(0,i).trim().replaceFirst("[,，;；]+$", "").trim();
            String right=input.substring(i+join.length()).trim().replaceFirst("^(?:就|则|才)\\s*", "").trim();
            if(left.isEmpty()||right.isEmpty())continue;
            try { valid.add(parseParts(left,right)); }
            catch(Rejected ignored) { /* Try another structurally valid separator, not a partial result. */ }
        }
        Map<String,Draft> unique=new LinkedHashMap<>();
        for(Draft d:valid) unique.put(signature(d),d);
        if(unique.size()!=1)throw new Rejected(unique.isEmpty()
                ?"有条件或动作没识别完整，原来的配置不变。可以把条件与动作分开写，不确定的关键词请加引号。"
                :"这句话有不止一种拆法。请用逗号分隔条件并给关键词加引号。");
        return unique.values().iterator().next();
    }

    private static Draft parseParts(String condition,String commands) throws Rejected {
        List<String> apps=new ArrayList<>();
        List<List<Term>> terms=new ArrayList<>();
        List<Action> actions=new ArrayList<>();
        Scope scope=null;Boolean portrait=null,locked=null;String evidence=null;
        boolean generic=false;
        for(String clause:split(condition,IF_JOIN)) {
            String part=clause.replaceFirst("^(?:如果|只要|每当|只在|仅在)\\s*","").trim();
            Matcher t=TEXT.matcher(part), pair=PAIR_STATE.matcher(part), dir=PORTRAIT.matcher(part);
            if(t.matches()) {
                String f=t.group(1), o=t.group(2);
                Field field=f.equals("标题")?Field.TITLE:f.equals("正文")?Field.BODY:Field.DEFAULT;
                Match op=o.equals("开头是")?Match.STARTS:o.equals("结尾是")||o.equals("末尾是")?Match.ENDS:
                        o.matches("不包含|不含有|不含|没有|排除")?Match.EXCLUDES:Match.CONTAINS;
                if(field==Field.DEFAULT&&(op==Match.STARTS||op==Match.ENDS))throw new Rejected("请说明要匹配标题还是正文。");
                terms.add(Collections.singletonList(new Term(field,op,literal(t.group(3)))));
            } else if(pair.matches()) {
                if(locked!=null||evidence!=null)throw new Rejected("屏幕锁定状态有冲突。");
                evidence=clause;
            } else if(LOCKED.matcher(part).matches()||UNLOCKED.matcher(part).matches()){
                if(locked!=null||evidence!=null)throw new Rejected("屏幕锁定状态有冲突。");
                locked=LOCKED.matcher(part).matches();
            } else if(dir.matches()){
                if(portrait!=null)throw new Rejected("横竖屏条件有冲突。");
                portrait=dir.group(1).startsWith("竖");
            } else if(EXPLICIT_ALL.matcher(part).matches()){
                if(scope!=null)throw new Rejected("应用范围有冲突。");
                scope=Scope.UNRESTRICTED;
            } else if(SITUATION.matcher(part).matches()){
                if(generic)throw new Rejected("重复的通知来源。");
                generic=true;
            } else {
                Matcher m=NAMED_EX.matcher(part);
                Scope candidate=Scope.NAMED_EXCLUDE;
                if(!m.matches()){
                    candidate=Scope.NAMED_INCLUDE;m=NAMED_A.matcher(part);
                    if(!m.matches())m=NAMED_B.matcher(part);
                }
                if(!m.matches()||scope!=null||APP_UNCLEAR.matcher(m.group(1)).find())
                    throw new Rejected("有未识别的条件。");
                String name=m.group(1).trim();
                if(name.equals("短信")||name.equals("来电"))throw new Rejected("暂不支持这类来源。");
                apps.add(name);scope=candidate;
            }
        }
        Integer count=null;
        int speech=0;
        for(String clause:split(commands,ACTION_JOIN)) {
            String part=clause.trim().replaceFirst("^(?:也|还要|请)\\s*", "");
            Matcher vibration=VIBRATE.matcher(part), voice=SPEAK.matcher(part);
            Action a;
            if(vibration.matches()) {
                a=Action.VIBRATE;String n=vibration.group(1);
                if(n!=null) count=n.matches("[0-9]+")?Integer.parseInt(n):"一二两三四五六七八九十".indexOf(n)+1;
                if(n!=null&&!n.matches("[0-9]+"))switch(n){
                    case "两":count=2;break;
                    case "三":count=3;break; case "四":count=4;break; case "五":count=5;break;
                    case "六":count=6;break; case "七":count=7;break; case "八":count=8;break;
                    case "九":count=9;break; case "十":count=10;break; default:break;
                }
            } else if(OPEN.matcher(part).matches()) a=Action.OPEN_NOTIFICATION;
            else if(COPY.matcher(part).matches()) a=Action.COPY_BODY;
            else if(BARRAGE.matcher(part).matches()) a=Action.BARRAGE;
            else if(voice.matches()) {
                if(++speech>1)throw new Rejected("有重复或冲突的朗读动作。");
                a=voice.group(1).equals("标题")?Action.SPEAK_TITLE:
                    voice.group(1).startsWith("标题")?Action.SPEAK_BOTH:Action.SPEAK_BODY;
            } else throw new Rejected("有未识别的动作。");
            if(actions.contains(a))throw new Rejected("同一个动作重复出现。");
            actions.add(a);
        }
        if(actions.isEmpty())throw new Rejected("没有明确的动作。");
        if(scope==null&&!generic&&terms.isEmpty()&&portrait==null&&locked==null&&evidence==null)
            throw new Rejected("没有明确的触发条件。");
        return new Draft(new RuleIntent(evidence==null?Kind.READY:Kind.REVIEW,
            scope==null?Scope.UNRESTRICTED:scope, Relation.ALL,apps,terms,portrait,locked,actions,count),
            evidence!=null,evidence);
    }

    private static String signature(Draft d) {
        RuleIntent a=d.intent;
        StringBuilder k=new StringBuilder().append(a.scope).append(a.appNames).append(a.portrait).append(a.locked)
            .append(d.lockEvidence).append(a.actions).append(a.vibrations);
        for(List<Term> g:a.textGroups)for(Term t:g) k.append(t.field).append(t.match).append(':').append(t.literal.length()).append(':').append(t.literal);
        return k.toString();
    }
    private static List<String> split(String input,String[] joins) throws Rejected {
        String s=mask(input);List<String> parts=new ArrayList<>();int start=0;
        for(int i=0;i<s.length();i++) {
            String x=at(s,i,joins);
            if(x==null)continue;
            String p=input.substring(start,i).trim();
            if(p.isEmpty())throw new Rejected("条件连接不完整。");
            parts.add(p);i+=x.length()-1;start=i+1;
        }
        String p=input.substring(start).trim();
        if(p.isEmpty())throw new Rejected("条件连接不完整。");
        parts.add(p);return parts;
    }
    private static String at(String s,int i,String[] words) {
        for(String word:words)if(s.startsWith(word,i))return word;
        return null;
    }
    private static String mask(String text) throws Rejected {
        StringBuilder out=new StringBuilder();char closing=0;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(closing!=0){out.append('\u0001');if(c==closing)closing=0;continue;}
            if(c=='「'||c=='“'||c=='"'){closing=c=='「'?'」':c=='“'?'”':'"';out.append('\u0001');}
            else {if(c=='」'||c=='”')throw new Rejected("引号没有成对。");out.append(c);}
        }
        if(closing!=0)throw new Rejected("引号没有成对。");
        return out.toString();
    }
    private static String literal(String raw) throws Rejected {
        String s=raw.trim();if(s.isEmpty())throw new Rejected("关键词为空。");
        if(s.startsWith("「")&&s.endsWith("」")||s.startsWith("“")&&s.endsWith("”")||s.startsWith("\"")&&s.endsWith("\"")){
            String quoted=s.substring(1,s.length()-1);
            if(quoted.trim().isEmpty()||quoted.matches("(?s).*[「」“”\"\\r\\n].*"))throw new Rejected("请只在引号中放一个完整关键词。");
            return quoted;
        }
        if(!VALUE.matcher(s).matches()||UNSAFE_VALUE.matcher(s).find())throw new Rejected("请把完整关键词放在引号中。");
        return s;
    }
}

