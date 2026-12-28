package dev.taiko.app

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.*
import android.widget.*
import java.io.*
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

class MainActivity:Activity(){
    val art by lazy{Artwork(applicationContext)}
    private val prefs by lazy { getSharedPreferences("play",0) }
    private val library by lazy { File(filesDir,"songs").apply{mkdirs()} }
    private val menu by lazy{MenuAudio(this)}
    fun click(confirm:Boolean=false)=menu.click(confirm)
    fun setOpt(key:String,value:Int){prefs.edit().putInt(key,value).apply()}
    fun practice(a:Long,b:Long){
        loop=if(b>a)a..b else null
        restart()
    }
    private fun badgeKey(e:Entry,d:Difficulty)="medal.${e.file.path}.${d.course}.${d.stars}"
    private fun medal(e:Entry,d:Difficulty)=listOf("","✓","FC","AP")[opt(badgeKey(e,d))]
    private var game:Stage?=null
    private var small=false
    private var auto=false
    private var selected:Pair<Song,File>?=null
    fun opt(key:String,default:Int=0)=prefs.getInt(key,default)
    private val tablet get()=resources.configuration.smallestScreenWidthDp>=600
    private val wideGrid get()=tablet && resources.configuration.screenWidthDp>=1080
    private fun dp(n:Int)=(n*resources.displayMetrics.density*if(tablet)1.2f else 1f).toInt()
    private fun sp(n:Int)=n*if(tablet)1.16f else 1f

    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        english=opt("english")==1
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if(android.os.Build.VERSION.SDK_INT>=30){
            window.decorView.windowInsetsController?.apply{
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        }
        val root=FrameLayout(this)
        root.addView(PulseSky(this))
        val title=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        val logo=ImageView(this).apply{
            setImageResource(R.drawable.festival_logo)
            scaleType=ImageView.ScaleType.FIT_CENTER
            contentDescription=getString(R.string.app_name)
        }
        title.addView(logo,(resources.displayMetrics.widthPixels*.72f).toInt(),
            (resources.displayMetrics.heightPixels*.57f).toInt())
        logo.arrive(0,-60,0,.91f)
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal)
        title.addView(progress,dp(225),dp(10))
        val hint=title.caption(ui("正在扫描曲库","Scanning library"),17).apply{letterSpacing=.22f}
        val pulse=android.animation.ObjectAnimator.ofFloat(hint,"alpha",1f,.42f,1f).apply{
            duration=1900;repeatCount=-1
        }
        root.addView(title)
        root.isSoundEffectsEnabled=false
        fun enter(){
            root.isClickable=false;click(true);pulse.cancel()
            title.animate().scaleX(1.12f).scaleY(1.12f).alpha(0f).setDuration(170)
                .withEndAction{if(!isFinishing && !isDestroyed)modesPage()}.start()
        }
        setContentView(root)
        fun index(){
            root.isClickable=false
            progress.isIndeterminate=true
            thread{
                try{
                    art
                    val library=shelf.scan(false){n,total->runOnUiThread{
                        if(!isDestroyed){
                            progress.isIndeterminate=total==0
                            if(total>0){progress.max=total;progress.progress=n}
                            hint.text=if(total==0)(if(english)"Scanning folders  $n" else "扫描目录  $n") else (if(english)"Indexing  $n / $total" else "索引  $n / $total")
                        }
                    }}
                    runOnUiThread{
                        if(!isDestroyed && !isFinishing){
                            progress.visibility=View.INVISIBLE
                            hint.text=(if(english)"${library.entries.size} tracks   ·   Tap to start" else "${library.entries.size} 曲   ·   轻触进入")
                            root.setOnClickListener{enter()}
                            if(motion())pulse.start()
                        }
                    }
                }catch(e:Exception){
                    android.util.Log.e("TaikoShelf","Startup scan",e)
                    runOnUiThread{hint.text=ui("扫描失败 · 轻触重试","Scan failed · Tap to retry");root.setOnClickListener{index()}}
                }
            }
        }
        index()
        root.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){}
            override fun onViewDetachedFromWindow(v:View){pulse.cancel()}
        })
    }

    private fun page(title:String):LinearLayout{
        val list=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(48),dp(16),dp(48),dp(32))
            setBackgroundColor(0xfff6efff.toInt())
            addView(TextView(context).apply{
                text=title;textSize=26f;setTextColor(0xff242534.toInt())
                setPadding(0,0,0,dp(10))
            })
        }
        setContentView(ScrollView(this).apply{isFillViewport=true;addView(list)})
        return list
    }
    private fun LinearLayout.action(label:String,accent:Boolean=false,run:()->Unit){
        addView(Button(context).apply{
            text=label;isAllCaps=false;textSize=17f
            setTextColor(Color.WHITE)
            background=android.graphics.drawable.GradientDrawable().apply{
                cornerRadius=dp(25).toFloat()
                setColor(if(accent) coral else violet)
            }
            layoutParams=LinearLayout.LayoutParams(-1,dp(49)).apply{bottomMargin=dp(7)}
            setOnClickListener{run()}
        })
    }

    private val shelf by lazy{Shelf(this)}
    private var generation=0
    private var entry:Entry?=null
    private var search=""
    private var remembered=""
    private var favoritesOnly=false
    private var sortMode=0
    private var scrollIndex=0
    private fun favorite(e:Entry)=opt("fav."+e.file.path)==1
    private var loop:LongRange?=null
    private var songMs=0
    private fun launchPicker(){
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
            type="*/*";addCategory(Intent.CATEGORY_OPENABLE);putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
        },10)
    }
    private fun screen(moving:Boolean=false):LinearLayout{
        val root=FrameLayout(this)
        root.addView(Festival(this,moving))
        val row=LinearLayout(this).apply{setPadding(dp(30),dp(12),dp(30),dp(12))}
        root.addView(row)
        setContentView(root)
        return row
    }
    private fun LinearLayout.panel(weight:Float):LinearLayout{
        val col=LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL}
        addView(col,LinearLayout.LayoutParams(0,-1,weight).apply{marginEnd=dp(9)})
        return col
    }
    private fun LinearLayout.caption(s:String,size:Int,color:Int=Color.WHITE):TextView{
        val label=TextView(context).apply{
            text=s;textSize=sp(size);setTextColor(color);gravity=Gravity.CENTER
            typeface=android.graphics.Typeface.DEFAULT_BOLD
            maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
        }
        addView(label,-1,-2)
        return label
    }
    private fun LinearLayout.chip(s:String,color:Int=violet,height:Int=42,f:()->Unit):TextView{
        val v=TextView(context).apply{
            text=s;gravity=Gravity.CENTER;textSize=sp(15)
            if(english){
                maxLines=1
                setAutoSizeTextTypeUniformWithConfiguration(9,sp(15).toInt(),1,android.util.TypedValue.COMPLEX_UNIT_SP)
            }
            typeface=android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(if(color==Color.WHITE)plum else Color.WHITE)
            background=pill(color,dp(24).toFloat());isClickable=true;pressFeedback()
            isSoundEffectsEnabled=false;setOnClickListener{click(color==coral);f()}
        }
        addView(v,LinearLayout.LayoutParams(if(orientation==LinearLayout.HORIZONTAL)0 else -1,dp(height),
            if(orientation==LinearLayout.HORIZONTAL)1f else 0f).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
        return v
    }
    private fun LinearLayout.strip()=LinearLayout(context).also{addView(it,-1,-2)}
    private var rank:String?=null
    private var star:String?=null
    private fun filterTitle()=when{
        rank==null && star==null->ui("难度","Level")
        else->star?.let{"★$it"}?:"●"
    }
    private fun difficultyDialog(levels:List<Difficulty>,apply:()->Unit){
        var c=rank
        var s=star
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),0)}
        fun render(){
            box.removeAllViews()
            box.strip().apply{
                chip(ui("全部","All"),if(c==null)coral else plum,38){c=null;render()}
                courses.forEach{s1->
                    chip(if(c==s1)"✓" else "●",courseColor(s1),38){c=s1;render()}.contentDescription=courseLabel(s1)
                }
            }
            val stars=((1..10).map{it.toString()}+levels.map{it.stars}).distinct().sortedBy{it.toDoubleOrNull()?:99.0}
            for(group in stars.chunked(5)){
                box.strip().apply{
                    group.forEach{value->
                        chip("★$value",if(value==s)coral else plum,38){
                            s=if(value==s)null else value;render()
                        }.alpha=if(levels.any{it.matches(c,value)})1f else .48f
                    }
                }
            }
        }
        render()
        AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(box)})
            .setNeutralButton(ui("重置","Reset")){_,_->rank=null;star=null;apply()}
            .setNegativeButton(ui("取消","Cancel"),null)
            .setPositiveButton(ui("确定","OK")){_,_->rank=c;star=s;apply()}.show()
    }
    private fun LinearLayout.icon(name:String,color:Int,f:()->Unit){
        addView(IconButton(context,name,if(color==Color.WHITE)plum else Color.WHITE).apply{
            background=pill(color,dp(22).toFloat());isSoundEffectsEnabled=false
            setOnClickListener{click();f()}
        },LinearLayout.LayoutParams(dp(54),dp(42)).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
    }
    private fun mods(refresh:()->Unit){
        var assist=opt("mod.roll")==1
        var m=mode
        var a=auto
        var tiny=small
        var rate=rateIndex
        val popup=Dialog(this)
        popup.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(16),dp(12),dp(16),dp(12))}
        box.background=pill(0xff221941.toInt(),dp(26).toFloat())
        var uniform=opt("mod.uniform")==1
        var bpm=opt("mod.bpm",180)
        var normal=opt("speed",100)
        val seek=SeekBar(this)
        val label=TextView(this).apply{
            gravity=Gravity.CENTER;textSize=16f;setTextColor(Color.WHITE)
            typeface=android.graphics.Typeface.DEFAULT_BOLD
        }
        fun update(){
            label.text=if(uniform)(if(english)"Constant    ${seek.progress} BPM" else "同速    ${seek.progress} BPM") else ui("流速    %.2f×","Scroll    %.2f×").format(seek.progress/100.0)
        }
        fun slider(){
            seek.max=if(uniform)600 else 400
            seek.min=if(uniform)30 else 25
            seek.progress=if(uniform)bpm else normal
            update()
        }
        val tiles=box.strip()
        val buttons=mutableListOf<TextView>()
        fun paint(){
            val flags=listOf(tiny,m==1,m==2,a,uniform,assist)
            buttons.forEachIndexed{i,v->
                v.isSelected=flags[i]
                v.background=pill(if(flags[i])violet else plum,dp(17).toFloat()).apply{
                    if(flags[i])setStroke(dp(2),0xffffda70.toInt())
                }
            }
        }
        listOf("小音符","翻转","随机","自动","同速","自动连打").forEachIndexed{i,name->
            buttons+=tiles.chip(iconLabel(name),plum,74){
                when(i){
                    0->tiny=!tiny
                    3->a=!a
                    5->assist=!assist
                    4->{
                        if(uniform)bpm=seek.progress else normal=seek.progress
                        uniform=!uniform;slider()
                    }
                    else->m=if(m==i)0 else i
                }
                paint();buttons[i].pop()
            }.apply{
                setPadding(0,dp(8),0,dp(7));textSize=13f
                setCompoundDrawables(null,Mark(name,Color.WHITE).apply{setBounds(0,0,dp(32),dp(32))},null,null)
            }
        }
        paint()
        box.addView(label,-1,dp(32))
        slider()
        box.strip().apply{
            chip("−",plum){seek.progress-=if(uniform)1 else 5}
            addView(seek,LinearLayout.LayoutParams(0,dp(48),4f))
            chip("+",plum){seek.progress+=if(uniform)1 else 5}
        }
        seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){update()}
            override fun onStartTrackingTouch(s:SeekBar){}
            override fun onStopTrackingTouch(s:SeekBar){}
        })
        val resetRate=box.rateControl(rate){rate=it}
        box.strip().apply{
            chip(ui("重置","Reset"),plum){
                resetRate();uniform=false;normal=100;bpm=180
                m=0;tiny=false;a=false;assist=false;slider();paint()
            }
            chip(ui("确定","OK"),coral){
                if(uniform)bpm=seek.progress else normal=seek.progress
                mode=m;small=tiny;auto=a;rateIndex=rate
                prefs.edit().putInt("mod.small",if(tiny)1 else 0).putInt("mod.auto",if(a)1 else 0)
                    .putInt("mod.roll",if(assist)1 else 0).putInt("mod.mode",m).putInt("mod.rate",rate).putInt("speed",normal)
                    .putInt("mod.uniform",if(uniform)1 else 0).putInt("mod.bpm",bpm).apply()
                popup.dismiss();refresh()
            }
        }
        popup.setContentView(ScrollView(this).apply{addView(box)})
        popup.window?.apply{
            setBackgroundDrawableResource(android.R.color.transparent)
            setDimAmount(.55f)
            setLayout(minOf(dp(520),resources.displayMetrics.widthPixels-dp(40)),-2)
        }
        popup.show()
        box.arrive(0,0,18,.86f)
        buttons.forEachIndexed{i,v->v.arrive(30L+i*18,0,9,.86f)}
    }
    private var exam:Exam?=null
    private var examSongs=listOf<Triple<Entry,Pair<Song,File>,Chart>>()
    private val scores=mutableListOf<Results>()
    var examGauge:Arcade?=null
        private set
    private fun resetExam(){
        exam=null;examGauge=null;examSongs=emptyList();scores.clear()
    }
    private var interlude:Interlude?=null
    fun examBars()=exam?.let{ExamBars(it,scores)}
    private fun transition(mark:String?,line:String,title:String,finish:()->Unit){
        val view=Interlude(this,mark,line,title){
            interlude=null
            finish()
        }
        interlude=view
        setContentView(view)
    }
    private fun LinearLayout.scrolling():LinearLayout{
        val scroller=ScrollView(context)
        addView(scroller,LinearLayout.LayoutParams(-1,0,1f))
        return LinearLayout(context).apply{orientation=LinearLayout.VERTICAL;scroller.addView(this)}
    }
    private var picked:Exam?=null
    private val amber=0xffffcf62.toInt()
    private val teal=0xff107f88.toInt()
    private fun danPage(){
        resetExam();active=null;selected=null;sheet=null;free=false;loop=null
        generation++;browsing=true
        menu.enter()
        val plans=shelf.scan(false){_,_->}.exams
        val row=screen(true)
        val left=row.panel(.32f)
        left.chip(ui("‹   段位道场","‹   Dan"),teal,38){modesPage()}
        val list=left.scrolling()
        val right=row.panel(.68f).apply{
            background=pill(0xe1261d4b.toInt(),dp(22).toFloat())
            setPadding(dp(12),dp(9),dp(12),dp(8))
        }
        if(plans.isEmpty()){right.caption(ui("暂无可用段位","No Dan courses found"),21);return}
        val buttons=mutableListOf<TextView>()
        fun show(plan:Exam){
            picked=plan
            buttons.forEachIndexed{i,v->v.background=pill(if(plans[i]==plan)teal else plum,dp(18).toFloat())}
            right.removeAllViews()
            right.caption(plan.title,24,amber)
            val body=right.scrolling()
            plan.songs.forEachIndexed{i,s->
                val line=body.strip()
                val title=line.caption("0${i+1}    "+if(s.hidden)"？？？" else s.entry.title,16)
                title.gravity=Gravity.CENTER_VERTICAL
                title.layoutParams=LinearLayout.LayoutParams(0,dp(36),1f)
                val level=line.caption(s.entry.levels.first{it.course==s.course}.toString(),14)
                level.background=pill(courseColor(s.course),dp(13).toFloat())
                level.layoutParams=LinearLayout.LayoutParams(dp(55),dp(27)).apply{gravity=Gravity.CENTER_VERTICAL}
            }
            body.caption((if(english)"Soul ≥ ${plan.gauge.red}%     Gold ${plan.gauge.gold}%" else "魂 ≥ ${plan.gauge.red}%     金 ${plan.gauge.gold}%"),15,amber)
            plan.rules.forEach{body.caption(it.display(emptyList()),15)}
            right.chip(ui("开始挑战","Start challenge"),coral){beginExam(plan)}
            body.arrive(dx=18,dy=0)
        }
        plans.forEach{plan->
            val key=plan.recordKey
            val medal=listOf("",ui("合格","Pass"),ui("金合格","Gold"))[opt(key)]
            val mark=listOf("","FC","AP")[opt(key+".mark")]
            buttons+=list.chip(listOf(plan.title,medal,mark).filter{it.isNotEmpty()}.joinToString("  "),plum,41){show(plan)}
        }
        val initial=plans.firstOrNull{it==picked}?:plans.first()
        show(initial)
        list.post{(list.parent as ScrollView).scrollTo(0,buttons[plans.indexOf(initial)].top)}
    }
    private fun beginExam(plan:Exam){
        resetExam()
        try{
            examSongs=plan.songs.map{s->
                val pair=s.entry.load()
                Triple(s.entry,pair,pair.first.charts.first{it.difficulty().course==s.course})
            }
            val combined=examSongs.first().third.copy(notes=examSongs.flatMap{it.third.notes})
            examGauge=Arcade(combined,plan.gauge.red)
            exam=plan
            rateIndex=0;small=false;auto=false;loop=null;mode=0
            nextExam()
        }catch(e:Exception){resetExam();toast(e.message?:ui("段位读取失败","Could not load course"));danPage()}
    }
    private fun nextExam(){
        val (e,pair,chart)=examSongs[scores.size]
        entry=e;selected=pair
        start(chart)
    }
    private fun examResult(plan:Exam,r:Results){
        scores+=r
        if(scores.size<plan.songs.size){
            val next=plan.songs[scores.size]
            transition(null,"${plan.title}   ·   NEXT   ${scores.size+1} / ${plan.songs.size}",
                if(next.hidden)"？？？" else next.entry.title){nextExam()}
            return
        }
        val tier=when{plan.pass(scores,true)->2;plan.pass(scores,false)->1;else->0}
        val mark=finishMark(scores)
        val key=plan.recordKey
        setOpt(key,maxOf(tier,opt(key)))
        if(mark!=null)setOpt(key+".mark",maxOf(opt(key+".mark"),if(mark=="AP")2 else 1))
        if(mark!=null)transition(mark,plan.title,if(mark=="AP")ui("全曲全良","ALL PERFECT") else ui("全曲全连","FULL COMBO")){danReport(plan,tier)}
        else danReport(plan,tier)
    }
    private fun danReport(plan:Exam,tier:Int){
        val row=screen(true)
        val left=row.panel(.34f)
        left.caption(plan.title,24)
        val seal=Crest(this,when(tier){2->43;1->347;else->245},listOf(ui("未","×"),ui("合","✓"),ui("金","G"))[tier])
        left.addView(seal,LinearLayout.LayoutParams(-1,0,1f))
        seal.arrive(120,0,0,.35f,-28f)
        left.caption(listOf(ui("不合格","Failed"),ui("合格","Pass"),ui("金合格","Gold"))[tier]+(finishMark(scores)?.let{"   $it"}?:""),23,if(tier==2)amber else Color.WHITE)
        left.chip(ui("返回道场","Back to Dan"),teal){danPage()}
        val right=row.panel(.66f)
        right.caption((if(english)"Total   ${scores.sumOf{it.score}}" else "总分   ${scores.sumOf{it.score}}"),22,amber)
        val body=right.scrolling()
        scores.forEachIndexed{i,s->
            body.caption("${plan.songs[i].entry.title}     ${s.score}",16)
            body.caption((if(english)"Great ${s.good}   OK ${s.ok}   Miss ${s.miss}   Roll ${s.bonus}" else "良 ${s.good}     可 ${s.ok}     不可 ${s.miss}     连打 ${s.bonus}"),13,0xffc1bcef.toInt())
        }
        fun grade(red:Boolean,gold:Boolean,text:String){
            body.caption((if(gold)ui("金   ","Gold    ") else if(red)ui("合   ","Pass    ") else "×   ")+text,15,
                if(gold)amber else if(red)0xff70efd8.toInt() else 0xffff809a.toInt())
        }
        val soul=scores.last().soul
        grade(soul>=plan.gauge.red,soul>=plan.gauge.gold,(if(english)"Soul $soul%    ≥ ${plan.gauge.red}%    Gold ${plan.gauge.gold}%" else "魂 $soul%    ≥ ${plan.gauge.red}%    金 ${plan.gauge.gold}%"))
        plan.rules.forEach{grade(it.check(scores,false),it.check(scores,true),it.display(scores))}
        right.chip(ui("再挑战","Retry"),coral){beginExam(plan)}
    }
    private var category=""
    private var folder=listOf<String>()
    private var special=""
    private var branchOnly=false
    private fun categoryTitle()=when{
        special.isNotEmpty()->special
        folder.isNotEmpty()->folder.last()
        category.isNotEmpty()->category
        else->ui("全部分类","All")
    }
    private fun categoryDialog(lib:Library,refresh:()->Unit){
        val all=lib.entries
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(10),dp(8),dp(10),dp(6))}
        val dialog=AlertDialog.Builder(this).setView(root).create()
        fun select(c:String="",path:List<String> = emptyList(),theme:String=""){
            category=c;folder=path;special=theme;scrollIndex=0
            dialog.dismiss();refresh()
        }
        val list=ListView(this).apply{dividerHeight=1}
        val header=root.strip()
        root.addView(list,-1,dp(if(tablet)310 else 190))
        var actions=listOf<()->Unit>()
        fun rows(items:List<Pair<String,()->Unit>>){
            actions=items.map{it.second}
            list.adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,items.map{it.first})
            list.setSelection(0)
        }
        list.setOnItemClickListener{_,_,i,_->click();actions[i]()}
        fun drill(path:List<String>){
            val subset=all.filter{it.group.folders.take(path.size)==path}
            val groups=subset.groupBy{it.group.folders.getOrNull(path.size)}
            val items=mutableListOf<Pair<String,()->Unit>>()
            if(path.isNotEmpty())items.add(ui("‹  上一级","‹  Up") to {drill(path.dropLast(1))})
            items.add((ui("选择  ","Select   ")+path.joinToString(" / ").ifBlank{ui("全部","All")}+"  ·  ${subset.size}") to {select(path=path)})
            groups.keys.filterNotNull().sorted().forEach{part->
                val children=groups.getValue(part)
                val nested=children.any{it.group.folders.size>path.size+1}
                items.add(("$part   ·   ${children.size}"+if(nested)"    ›" else "") to {
                    if(nested)drill(path+part) else select(path=path+part)
                })
            }
            rows(items)
        }
        fun groups(){
            val items=mutableListOf<Pair<String,()->Unit>>()
            items.add((if(english)"All genres    ${all.size}" else "全部分类    ${all.size}") to {select()})
            all.groupBy{it.group.name}.entries.sortedBy{it.value.first().group.groupOrder}.forEach{(name,tracks)->
                items.add("$name    ${tracks.size}" to {select(c=name)})
            }
            lib.specials.sorted().forEach{name->
                val n=all.count{specialMatch(name,it.query)}
                items.add((if(english)"$name    $n  ·  Auto" else "$name    $n  ·  自动匹配") to {select(theme=name)})
            }
            rows(items)
        }
        header.chip(ui("分类","Genres"),violet,36){groups()}
        header.chip(ui("文件夹","Folders"),violet,36){drill(emptyList())}
        header.chip(if(branchOnly)ui("分支 ✓","Branches ✓") else ui("分支","Branches"),if(branchOnly)coral else violet,36){
            branchOnly=!branchOnly;dialog.dismiss();refresh()
        }
        groups();dialog.show()
    }
    var free=false
        private set
    private var browsing=false
    private var selectedCourse:String?=null
    private var sheet:PracticeSheet?=null
    private var fromResult=false
    private var steps:StepView?=null

    private fun modesPage(){
        generation++;browsing=false
        val row=screen(true).apply{gravity=Gravity.CENTER}
        menu.enter()
        for(i in 0..2){
            val practice=i==1
            val card=row.panel(1f)
            card.layoutParams=(card.layoutParams as LinearLayout.LayoutParams).apply{
                height=(resources.displayMetrics.heightPixels*.64f).toInt()
                setMargins(dp(6),0,dp(6),0)
            }
            card.gravity=Gravity.CENTER
            card.background=pill(listOf(coral,violet,teal)[i],dp(32).toFloat())
            card.addView(if(i==2)Crest(this,168,ui("段","D")) else ModeArt(this,practice),-1,(resources.displayMetrics.heightPixels*.27f).toInt())
            card.caption(listOf(ui("通常模式","Normal"),ui("自由练习","Practice"),ui("段位道场","Dan"))[i],23)
            card.caption(listOf(ui("挑战最佳成绩","Beat your best"),ui("选段 · 跟打 · 手序","Loop · Step through"),ui("连续挑战 · 考核","Course challenge"))[i],13)
            card.pressFeedback();card.isSoundEffectsEnabled=false
            card.setOnClickListener{click(true);free=practice;if(i==2)danPage() else home()}
            card.arrive(i*75L,0,28,.90f)
        }
    }

    fun home(force:Boolean=false){
        browsing=true;sheet=null;fromResult=false
        resetExam()
        menu.enter()
        selected=null;active=null;inSettings=false;loop=null
        small=opt("mod.small")==1;auto=opt("mod.auto")==1
        mode=opt("mod.mode");rateIndex=opt("mod.rate")
        val token=++generation
        val row=screen(true)
        val left=row.panel(if(wideGrid).34f else .38f).apply{
            background=pill(0xe1261d4b.toInt(),dp(22).toFloat())
            setPadding(dp(8),dp(6),dp(8),dp(6))
        }
        left.arrive(dx=-35,dy=0)
        val right=row.panel(if(wideGrid).66f else .62f)
        val nav=right.strip()
        nav.chip(if(free)ui("‹  练习","‹  Practice") else ui("‹  通常","‹  Normal"),if(free)violet else coral,38){modesPage()}
        val picker=nav.chip(categoryTitle(),plum,38){}
        picker.setSingleLine();picker.ellipsize=android.text.TextUtils.TruncateAt.END
        picker.isEnabled=false
        (picker.layoutParams as LinearLayout.LayoutParams).weight=1.9f
        val favFilter=nav.chip(ui("收藏","Stars"),if(favoritesOnly)coral else plum,38){
            favoritesOnly=!favoritesOnly;scrollIndex=0;home()
        }
        favFilter.isSelected=favoritesOnly
        nav.chip(listOf(ui("曲名","Title"),"BPM ↓",ui("分数 ↓","Score ↓"),ui("最新","Latest"),ui("原顺序","Default"))[sortMode],plum,38){
            sortMode=(sortMode+1)%5;scrollIndex=0;home()
        }
        nav.icon("设置",Color.WHITE){menu.stop();generation++;settings()}
        val top=right.strip()
        val field=EditText(this).apply{
            hint=ui("搜索曲目、作者…","Search songs, artists…");setHintTextColor(0xff807593.toInt())
            setTextColor(plum);setSingleLine();textSize=sp(15);setText(search)
            setPadding(dp(14),0,dp(40),0);background=pill(Color.WHITE,dp(24).toFloat())
            imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_DONE or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        val clear=ImageButton(this).apply{
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(plum);background=null;contentDescription=ui("清空搜索","Clear search")
            visibility=if(search.isBlank())View.GONE else View.VISIBLE
            isSoundEffectsEnabled=false;pressFeedback()
            setOnClickListener{click();field.text.clear()}
        }
        val searchBox=FrameLayout(this).apply{
            addView(field,-1,-1)
            addView(clear,FrameLayout.LayoutParams(dp(40),-1,Gravity.END))
        }
        top.addView(searchBox,LinearLayout.LayoutParams(0,dp(42),3.2f).apply{topMargin=dp(3)})
        val difficulty=top.chip(filterTitle(),rank?.let{courseColor(it)}?:if(star!=null)coral else plum){}
        val random=IconButton(this,"随机选曲",Color.WHITE).apply{
            background=pill(violet,dp(22).toFloat());isEnabled=false
        }
        top.addView(random,LinearLayout.LayoutParams(dp(48),dp(42)).apply{topMargin=dp(3)})
        top.icon("刷新",plum){home(true)}
        top.icon("导入",coral){launchPicker()}
        nav.arrive(30,0,-14);top.arrive(60,14,0)
        val status=right.caption(ui("正在读取曲库…","Loading library…"),13)
        val songs=GridView(this).apply{
            isFastScrollEnabled=true
            numColumns=if(wideGrid)3 else 2;horizontalSpacing=dp(6);verticalSpacing=dp(5)
            selector=android.graphics.drawable.ColorDrawable(0)
        }
        right.addView(songs,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=dp(7)})
        songs.arrive(80,28,0)
        var all=listOf<Entry>()
        var filtered=all
        var errors=listOf<String>()
        var previewId=0
        val records=BestScores(prefs.all)
        fun level(e:Entry):Difficulty?{
            val course=rank?:selectedCourse
            return e.levels.firstOrNull{it.matches(course,star)}
                ?:if(star!=null)e.levels.firstOrNull{it.matches(rank,star)} else null
        }
        fun score(e:Entry)=records.get(recordId(e.file),level(e))
        fun byScore(items:List<Entry>):List<Entry>{
            val points=items.associate{it.file to (score(it)?:-1)}
            return items.sortedByDescending{points[it.file]}
        }
        val adapter=object:BaseAdapter(){
            override fun getCount()=filtered.size
            override fun getItem(i:Int)=filtered[i]
            override fun getItemId(i:Int)=i.toLong()
            override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
                val e=getItem(i)
                val tile=recycled as? FrameLayout ?: FrameLayout(this@MainActivity).apply{
                    addView(TextView(context),-1,-1)
                    addView(TextView(context).apply{
                        gravity=Gravity.END or Gravity.CENTER_VERTICAL
                        typeface=android.graphics.Typeface.DEFAULT_BOLD;textSize=12f
                        setSingleLine();includeFontPadding=false
                    },FrameLayout.LayoutParams(dp(72),dp(21),Gravity.END or Gravity.BOTTOM).apply{bottomMargin=dp(2)})
                }
                val focus=level(e)
                (tile.getChildAt(1) as TextView).apply{
                    text=score(e)?.let{"%,d".format(it)}?:if(focus!=null)"—" else ""
                    setTextColor(focus?.let{courseColor(it.course)}?:plum)
                }
                tile.apply{
                    layoutParams=AbsListView.LayoutParams(-1,dp(46))
                    setPadding(dp(10),0,dp(6),0)
                    val on=e.file.path==remembered
                    background=pill(if(on)0xffffdc69.toInt() else 0xfaffffff.toInt(),dp(18).toFloat())
                }
                (tile.getChildAt(0) as TextView).apply{
                    gravity=Gravity.CENTER_VERTICAL
                    textSize=if(wideGrid)14f else sp(13);setTextColor(plum);typeface=android.graphics.Typeface.DEFAULT_BOLD
                    maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
                    val title=android.text.TextUtils.ellipsize(e.title,paint,(parent.width.toFloat()/songs.numColumns-dp(38)).coerceAtLeast(60f),android.text.TextUtils.TruncateAt.END)
                    val fav=favorite(e)
                    val line=android.text.SpannableStringBuilder((if(fav)"\uFFFC  " else if(e.branched)"⑂  " else "")+title+"\n")
                    if(fav){
                        val mark=Mark("已收藏",0xffe47c11.toInt()).apply{setBounds(0,0,dp(14),dp(14))}
                        line.setSpan(android.text.style.ImageSpan(mark),0,1,33)
                    }
                    val from=line.length
                    e.levels.forEach{d->
                        val start=line.length
                        line.append(d.toString()+if(d==focus)medal(e,d) else "")
                        val color=when(d.course){
                            "简"->0xff087760.toInt();"普"->0xff1358a4.toInt();"难"->0xff994510.toInt()
                            "鬼"->0xffbe154b.toInt();else->plum
                        }
                        line.setSpan(android.text.style.ForegroundColorSpan(color),start,line.length,33)
                        if(d==focus)line.setSpan(android.text.style.UnderlineSpan(),start,line.length,33)
                        line.append(" ")
                    }
                    line.setSpan(android.text.style.RelativeSizeSpan(if(e.levels.size>=5).83f else .92f),from,line.length,33)
                    text=line
                }
                return tile
            }
        }
        songs.adapter=adapter
        lateinit var refreshList:()->Unit
        fun select(e:Entry?,listen:Boolean){
            val id=++previewId
            if(entry?.file!=e?.file){menu.stopPreview();loop=null}
            entry=e;selected=null;songMs=0
            left.removeAllViews()
            if(e==null){
                menu.stopPreview()
                if(all.isEmpty()){
                    left.addView(View(this),LinearLayout.LayoutParams(-1,0,1f))
                    left.caption(ui("曲库为空","No songs"),21)
                    left.caption(ui("一同选择 TJA 和对应音频","Select a TJA and its audio"),14,0xffc7c4f5.toInt())
                    left.strip().chip(ui("导入歌曲","Import song"),coral){launchPicker()}
                    left.addView(View(this),LinearLayout.LayoutParams(-1,0,1f))
                }else left.caption(ui("暂无匹配歌曲","No matches"),16).layoutParams=LinearLayout.LayoutParams(-1,-1)
                return
            }
            remembered=e.file.path
            val header=left.strip().apply{gravity=Gravity.CENTER_VERTICAL}
            val title=header.caption(e.title,18)
            title.layoutParams=LinearLayout.LayoutParams(0,dp(41),1f)
            title.setSingleLine();title.ellipsize=android.text.TextUtils.TruncateAt.MARQUEE
            title.isSelected=true;title.marqueeRepeatLimit=-1
            val favoriteButton=IconButton(this,"收藏",Color.WHITE)
            fun updateStar(){
                favoriteButton.isSelected=favorite(e)
                val label=if(favoriteButton.isSelected)"已收藏" else "收藏"
                favoriteButton.contentDescription=iconLabel(label)
                favoriteButton.tooltipText=iconLabel(label)
                favoriteButton.invalidate()
            }
            updateStar()
            header.addView(favoriteButton.apply{
                isSoundEffectsEnabled=false
                setOnClickListener{
                    click();setOpt("fav."+e.file.path,if(favorite(e))0 else 1)
                    if(favoritesOnly)refreshList() else {updateStar();adapter.notifyDataSetChanged()}
                }
            },dp(42),dp(42))
            left.cover(e)
            header.arrive(0,-12,0)
            left.caption("BPM ${e.bpm}    "+e.artist.ifBlank{e.file.nameWithoutExtension},12,0xffd7cef8.toInt())
            val levels=left.strip().apply{gravity=Gravity.CENTER;minimumHeight=dp(52)}
            val info=left.strip().apply{gravity=Gravity.CENTER}
            val best=info.caption("",17,0xffffd664.toInt())
            best.layoutParams=LinearLayout.LayoutParams(0,dp(36),1.6f)
            val grade=Badge(this)
            info.addView(grade)
            grade.layoutParams=LinearLayout.LayoutParams(0,dp(36),.65f)
            val flags=left.caption("",12,0xffa6e8ff.toInt()).apply{minimumHeight=dp(18)}
            val controls=left.strip().apply{minimumHeight=dp(50)}
            var chosen:Chart?=null
            fun refresh(){
                val uniform=opt("mod.uniform")==1
                val speed=if(uniform)"${opt("mod.bpm",180)} BPM" else "%.2f×".format(opt("speed",100)/100.0)
                val options=listOfNotNull(speed,if(small)ui("小","Small") else null,modes[mode].takeIf{mode!=0},
                    if(auto)"AUTO" else null,if(opt("mod.roll")==1)ui("自动连打","Auto roll") else null,
                    if(rateIndex!=0)"${rates[rateIndex]}%" else null)
                flags.text=loop?.let{"${stamp(it.first)} – ${stamp(it.last)}"}?:options.joinToString("  ·  ")
                controls.removeAllViews()
                controls.chip("MOD",if(options.size>1 || uniform)violet else plum,44){mods{refresh()}}
                if(!free)controls.icon("循环",if(loop==null)plum else violet){loopDialog{refresh()}}
                val play=controls.chip(if(free)ui("谱面选段","Select bars") else if(loop==null)ui("▶  开始","▶  Play") else ui("▶  循环","▶  Loop"),coral,44){
                    chosen?.let{
                        scrollIndex=songs.firstVisiblePosition.coerceAtLeast(0)
                        if(free)openSheet(it) else start(it)
                    }
                }
                (play.layoutParams as LinearLayout.LayoutParams).weight=1.55f
                play.isEnabled=chosen!=null;play.alpha=if(chosen==null).4f else 1f
            }
            fun pick(chart:Chart){
                chosen=chart
                val course=chart.difficulty().course
                if(selectedCourse!=course){
                    selectedCourse=course
                    if(sortMode==2 && rank==null){
                        filtered=byScore(filtered)
                        songs.setSelection(0)
                    }
                    adapter.notifyDataSetChanged()
                }
                val record=key(chart)
                val previous=record.replaceFirst("ac16.","record.")
                best.text=when{
                    prefs.contains(record)->"BEST   %,d".format(opt(record))
                    prefs.contains(previous)->ui("旧版   %,d","Legacy   %,d").format(opt(previous))
                    else->"BEST   —"
                }
                val rankName=prefs.getString("$record.rating",null)
                grade.emblem=art.rank(rankName);grade.contentDescription=rankName?:ui("暂无评级","Unrated")
                for(i in 0 until levels.childCount){
                    val v=levels.getChildAt(i)
                    val on=v.tag===chart
                    v.isSelected=on
                    v.alpha=if(on)1f else .83f
                    v.background=pill(courseColor((v.tag as Chart).difficulty().course),dp(12).toFloat()).apply{
                        if(on)setStroke(dp(2),0xffffde71.toInt())
                    }
                }
                best.pop();grade.pop()
                refresh()
            }
            best.text="…"
            refresh()
            controls.getChildAt(1).isEnabled=false
            fun stillHere()=token==generation && id==previewId && !isDestroyed && left.isAttachedToWindow
            left.postDelayed({
                if(!stillHere())return@postDelayed
                thread{
                    val data=runCatching{e.load()}
                    val length=data.getOrNull()?.let{pair->runCatching{
                        val reader=android.media.MediaMetadataRetriever()
                        try{
                            reader.setDataSource(pair.second.path)
                            reader.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull()
                        }finally{reader.release()}
                    }.getOrNull()}?:0
                    runOnUiThread{
                        if(!stillHere())return@runOnUiThread
                        val pair=data.getOrNull()
                        if(pair==null){best.text=ui("读取失败","Load failed");return@runOnUiThread}
                        selected=pair;songMs=length
                        val charts=pair.first.charts.sortedBy{courses.indexOf(it.difficulty().course)}
                        val last=prefs.getString("last."+e.file.path,null)
                        val matches=charts.filter{it.difficulty().matches(rank,star)}.ifEmpty{charts}
                        for(chart in matches){
                            val d=chart.difficulty()
                            val medal=medal(e,d)
                            levels.chip("$d"+if(medal.isEmpty())"" else "\n$medal",courseColor(d.course),46){
                                prefs.edit().putString("last."+e.file.path,key(chart)).apply()
                                pick(chart);levels.getChildAt(matches.indexOf(chart))?.pop()
                            }.apply{
                                tag=chart;textSize=sp(if(medal.isEmpty())15 else 13)
                                contentDescription=courseLabel(d.course)+text.toString()
                                arrive((levels.childCount-1)*24L,0,10,.88f)
                            }
                        }
                        pick(matches.firstOrNull{key(it)==last}?:matches.first())
                        if(listen && hasWindowFocus() && game==null)menu.demo(pair.second,pair.first.demoMs)
                    }
                }
            },45)
        }
        fun filter(){
            picker.text=categoryTitle()+if(branchOnly)ui(" · 分支"," · Branch") else ""
            val matches=all.filter{
                (category.isEmpty() || category==it.group.name) &&
                (special.isEmpty() || specialMatch(special,it.query)) &&
                (folder.isEmpty() || it.group.folders.take(folder.size)==folder) &&
                (!branchOnly || it.branched) && (!favoritesOnly || favorite(it)) && it.query.contains(search,true) && it.levels.any{d->d.matches(rank,star)}}
            filtered=when(sortMode){
                1->matches.sortedByDescending{it.bpm.toDoubleOrNull()?:0.0}
                2->byScore(matches)
                3->matches.sortedByDescending{it.modified}
                4->matches.sortedWith(compareBy({it.group.groupOrder},{it.group.order},{it.title}))
                else->matches
            }
            val e=filtered.find{it.file.path==remembered}?:filtered.firstOrNull()
            if(e!=null)remembered=e.file.path
            random.isEnabled=filtered.isNotEmpty()
            random.alpha=if(random.isEnabled)1f else .4f
            select(e,false);adapter.notifyDataSetChanged()
            status.text=(if(english)"Songs   ${filtered.size} / ${all.size}" else "曲库   ${filtered.size} / ${all.size}")+if(errors.isEmpty())"" else (if(english)"    ${errors.size} errors · Details" else "    ${errors.size} 个错误 · 查看")
        }
        refreshList={filter()}
        random.setOnClickListener{
            if(filtered.isEmpty())return@setOnClickListener
            click()
            var i=filtered.indices.random()
            if(filtered.size>1 && filtered[i].file.path==remembered)i=(i+(1 until filtered.size).random())%filtered.size
            val pick=filtered[i]
            remembered=pick.file.path
            songs.setSelection(i);select(pick,true);adapter.notifyDataSetChanged()
        }
        difficulty.setOnClickListener{click()
            difficultyDialog(all.flatMap{it.levels}){
                difficulty.text=filterTitle()
                difficulty.background=pill(rank?.let{courseColor(it)}?:if(star!=null)coral else plum,dp(24).toFloat())
                scrollIndex=0;filter();songs.setSelection(0)
            }
        }
        status.setOnClickListener{if(errors.isNotEmpty())AlertDialog.Builder(this).setTitle((if(english)"Scan errors · ${errors.size}" else "扫描异常 · ${errors.size}")).setItems(errors.toTypedArray()){_,i->AlertDialog.Builder(this).setMessage(errors[i]).show()}.show()}
        songs.setOnItemClickListener{_,_,i,_->
            click()
            field.clearFocus()
            getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken,0)
            select(filtered[i],true);adapter.notifyDataSetChanged()
        }
        songs.setOnItemLongClickListener{_,_,i,_->
            val e=filtered[i]
            prefs.edit().putInt("fav."+e.file.path,if(favorite(e))0 else 1).apply()
            remembered=e.file.path;filter();true
        }
        field.addTextChangedListener(object:android.text.TextWatcher{
            override fun afterTextChanged(s:android.text.Editable?){clear.visibility=if(s.isNullOrEmpty())View.GONE else View.VISIBLE
                search=s.toString().trim();scrollIndex=0;filter();songs.setSelection(0)}
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
        })
        thread{
            val result=shelf.scan(force){n,total->
                runOnUiThread{if(token==generation && !isDestroyed)status.text=(if(english)"Indexing   $n / $total" else "索引   $n / $total")}
            }
            runOnUiThread{if(token==generation && !isDestroyed){
                all=result.entries;errors=result.errors
                picker.isEnabled=true
                picker.setOnClickListener{click();categoryDialog(result){filter();songs.setSelection(0)}}
                filter();songs.setSelection(scrollIndex.coerceAtMost((filtered.size-1).coerceAtLeast(0)))
            }}
        }
    }
    private var calibration:Calibration?=null
    private fun calibrate(){
        menu.stop()
        val row=screen()
        val tools=row.panel(.24f)
        tools.gravity=Gravity.CENTER
        tools.caption(ui("自动校准","Calibration"),20)
        tools.chip(ui("‹  设置","‹  Settings"),plum){settings()}
        tools.chip(ui("重测","Retry"),violet){calibrate()}
        val panel=row.panel(.76f)
        lateinit var meter:Calibration
        val apply=tools.chip(ui("应用","Apply"),coral){
            if(meter.stable){
                prefs.edit().putInt("judge",meter.judgement).putInt("visual",meter.picture).apply()
                settings()
            }
        }
        apply.isEnabled=false;apply.alpha=.35f
        meter=Calibration(this){
            apply.isEnabled=meter.stable;apply.alpha=if(meter.stable)1f else .35f
        }
        calibration=meter
        panel.addView(meter,-1,-1)
    }
    private var editingPads=false
    fun settings(){
        editingPads=false
        calibration=null
        inSettings=true
        val row=screen()
        // Increase touch targets in tall landscape windows, without changing system density.
        val scale=if(tablet)(resources.configuration.screenHeightDp/350f).coerceIn(1.2f,2.1f) else 1f
        fun sz(n:Int)=(n*resources.displayMetrics.density*scale).toInt()
        fun button(n:Int)=if(tablet)(n*scale/1.2f).toInt() else n
        val cyan=0xff70eaff.toInt()
        val surface=0xff403674.toInt()
        fun column(title:String,weight:Float):LinearLayout{
            val pane=row.panel(weight).apply{
                background=pill(0xf2231d48.toInt(),sz(18).toFloat())
                setPadding(sz(7),sz(4),sz(7),sz(6))
            }
            pane.arrive(row.childCount*32L)
            pane.caption(title,17).apply{height=sz(34)}
            val col=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            pane.addView(ScrollView(this).apply{addView(col)},-1,-1)
            return col
        }
        fun LinearLayout.toggle(key:String,name:String){
            val item=chip(name,surface,button(if(tablet)37 else 35)){}
            fun paint(){
                val enabled=opt(key,1)==1
                item.isSelected=enabled
                item.setTextColor(if(enabled)Color.WHITE else 0xffc7bfde.toInt())
                item.background=pill(if(enabled)violet else surface,sz(13).toFloat())
                item.setCompoundDrawables(pill(if(enabled)cyan else 0xff968bb7.toInt(),sz(5).toFloat())
                    .apply{setBounds(0,0,sz(7),sz(7))},null,null,null)
            }
            item.textSize=sp(13);item.setPadding(sz(7),0,sz(5),0)
            item.setOnClickListener{click();setOpt(key,1-opt(key,1));paint()}
            paint()
        }
        fun LinearLayout.slider(label:String,key:String,start:Int,end:Int,default:Int,unit:String){
            val card=LinearLayout(context).apply{
                orientation=LinearLayout.VERTICAL
                background=pill(surface,sz(12).toFloat())
            }
            addView(card,LinearLayout.LayoutParams(-1,sz(56)).apply{setMargins(sz(2),sz(3),sz(2),sz(2))})
            val header=card.strip().apply{setPadding(sz(12),sz(3),sz(12),0)}
            header.caption(label,13).apply{
                gravity=Gravity.START or Gravity.CENTER_VERTICAL
                layoutParams=LinearLayout.LayoutParams(0,sz(19),1f)
            }
            val value=header.caption("",13,cyan).apply{
                gravity=Gravity.END or Gravity.CENTER_VERTICAL
                layoutParams=LinearLayout.LayoutParams(-2,sz(19))
            }
            val controls=card.strip()
            val seek=SeekBar(context).apply{
                min=start;max=end;progress=opt(key,default)
                contentDescription=label
                progressTintList=android.content.res.ColorStateList.valueOf(cyan)
                progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xff766ca9.toInt())
                thumbTintList=android.content.res.ColorStateList.valueOf(Color.WHITE)
            }
            fun adjust(sign:Int){
                controls.addView(TextView(context).apply{
                    text=if(sign<0)"−" else "+"
                    gravity=Gravity.CENTER;textSize=sp(19);setTextColor(Color.WHITE)
                    isSoundEffectsEnabled=false;pressFeedback()
                    setOnClickListener{click();seek.progress+=sign}
                },sz(38),sz(34))
            }
            adjust(-1)
            controls.addView(seek,LinearLayout.LayoutParams(0,sz(34),1f))
            adjust(1)
            value.text="${seek.progress}$unit"
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){
                    value.text="$n$unit";setOpt(key,n)
                }
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
            })
        }
        column(ui("演奏设置","Gameplay"),.28f).apply{
            chip(ui("‹  返回曲库","‹  Library"),coral,button(35)){home()}
            chip(ui("语言  ·  English","Language  ·  中文"),surface,button(35)){
                english=!english
                setOpt("english",if(english)1 else 0)
                settings()
            }
            chip(ui("鼓面编辑","Edit pads"),surface,button(35)){editingPads=true;setContentView(EditPads(this@MainActivity))}
            chip(ui("自动校准","Calibration"),surface,button(35)){calibrate()}
            chip(ui("试打鼓声","Test sounds"),surface,button(35)){audition()}
            strip().apply{toggle("fps","FPS");toggle("flight",ui("飞出","Flight"))}
            strip().apply{toggle("clicks",ui("按键音","Clicks"));toggle("demo",ui("试听","Preview"))}
            toggle("motion",ui("增强动效","Effects"))
        }
        column(ui("声音与操作","Sound & controls"),.36f).apply{
            slider(ui("鼓声音量","Drums"),"drumVolume",0,100,100,"%")
            slider(ui("音乐音量","Music"),"musicVolume",0,100,65,"%")
            slider(ui("咚区域比例","Center size"),"ratio",25,90,62,"%")
            slider(ui("音符流速","Scroll speed"),"speed",25,400,100,"%")
            strip().apply{
                chip(if(opt("classic")==0)ui("木胴鼓","Acoustic") else ui("电子鼓","Electronic"),surface,button(39)){}.apply{
                    setOnClickListener{
                        click();setOpt("classic",1-opt("classic"))
                        text=if(opt("classic")==0)ui("木胴鼓","Acoustic") else ui("电子鼓","Electronic")
                    }
                }
                val layouts=listOf(ui("双鼓","Dual"),ui("单鼓","Single"),ui("四分区","4 zones"))
                chip(layouts[opt("layout")],surface,button(39)){}.apply{
                    setOnClickListener{
                        click();setOpt("layout",(opt("layout")+1)%layouts.size)
                        text=layouts[opt("layout")]
                    }
                }
            }
        }
        column(ui("时间校准","Timing"),.36f).apply{
            slider(ui("自动鼓声提前","Auto hit lead"),"lead",-100,200,25," ms")
            slider(ui("全局偏移","Global offset"),"offset",-300,300,0," ms")
            slider(ui("判定偏移","Hit offset"),"judge",-500,500,0," ms")
            slider(ui("画面偏移","Visual offset"),"visual",-500,500,0," ms")
            caption(ui("正值延后 · 鼓声提前量相反","+ delays · Lead is reversed"),12,cyan).apply{height=sz(40)}
        }
    }
    fun setRate(percent:Int){
        rateIndex=rates.indexOf(percent)
        setOpt("mod.rate",rateIndex)
    }
    val rates=listOf(100,75,50,85,90,110,125,150)
    // Preserve the original index order for existing MOD preferences.
    private val rateOrder=rates.indices.sortedBy{rates[it]}
    private fun LinearLayout.rateControl(initial:Int,change:(Int)->Unit):()->Unit{
        val row=strip()
        var index=initial
        lateinit var label:TextView
        fun select(next:Int){
            index=next
            label.text=(if(english)"Rate  ${rates[index]}%" else "曲速  ${rates[index]}%")
            change(index)
        }
        fun step(delta:Int)=select(rateOrder[(rateOrder.indexOf(index)+delta).coerceIn(rateOrder.indices)])
        row.chip("−",plum){step(-1)}
        label=row.caption((if(english)"Rate  ${rates[index]}%" else "曲速  ${rates[index]}%"),16).apply{
            layoutParams=LinearLayout.LayoutParams(0,dp(48),3f)
            isSoundEffectsEnabled=false
            setOnClickListener{click();select(0)}
        }
        row.chip("+",plum){step(1)}
        return {select(0)}
    }
    private var rateIndex=0
    private var mode=0
    private val modes get()=listOf(ui("原谱","Original"),ui("翻转","Swap"),ui("随机","Random"))
    private var active:Chart?=null
    private var preview:Drums?=null
    private var inSettings=false
    private fun endPreview(){preview?.release();preview=null}
    private fun audition(){
        endPreview()
        val drums=Drums(this)
        preview=drums
        val v=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL
            for(center in listOf(true,false)){
                addView(Button(context).apply{
                    text=if(center)ui("咚","Don") else ui("咔","Ka")
                    textSize=28f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(if(center)0xffed503d.toInt() else 0xff279cb8.toInt())
                    setOnTouchListener{_,e->
                        if(e.actionMasked==MotionEvent.ACTION_DOWN && preview===drums)drums.play(center)
                        true
                    }
                },LinearLayout.LayoutParams(0,dp(138),1f))
            }
        }
        AlertDialog.Builder(this).setTitle(ui("试听鼓声","Test sounds")).setView(v).setPositiveButton(ui("完成","Done"),null)
            .setOnDismissListener{endPreview()}.show()
    }
    private fun recordId(file:File)=if(file.path.startsWith(filesDir.path+"/"))file.parentFile!!.name else file.path
    private fun key(chart:Chart)="ac16.${recordId(entry!!.file)}.${chart.name}.${chart.level}"
    private fun stamp(ms:Long)="%02d:%02d.%d".format(ms/60000,ms/1000%60,ms/100%10)
    private fun loopDialog(refresh:()->Unit){
        if(songMs<1200){toast(ui("音频太短或时长未知","Audio too short or duration unknown"));return}
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),0,dp(20),0)}
        val total=songMs/100
        val label=panel.caption("",17)
        val a=SeekBar(this).apply{max=total-10;progress=(loop?.first?.div(100)?.toInt()?:0)}
        val b=SeekBar(this).apply{max=total;progress=loop?.last?.div(100)?.toInt()?:minOf(150,total)}
        fun update(){
            label.text="A   ${stamp(a.progress*100L)}        B   ${stamp(b.progress*100L)}"
        }
        for(bar in listOf(a,b)){
            panel.addView(bar,-1,dp(44))
            bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){
                    if(user && b.progress-a.progress<10){
                        if(s==a)b.progress=a.progress+10 else {
                            a.progress=(b.progress-10).coerceAtLeast(0)
                            if(b.progress<10)b.progress=10
                        }
                    }
                    update()
                }
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
            })
        }
        update()
        AlertDialog.Builder(this).setTitle(ui("选段练习   ·   上方起点，下方终点","Loop   ·   Start above, end below")).setView(panel)
            .setPositiveButton(ui("开启循环","Loop")){_,_->loop=a.progress*100L..b.progress*100L;refresh()}
            .setNegativeButton(ui("取消","Cancel"),null).setNeutralButton(ui("关闭循环","Off")){_,_->loop=null;refresh()}.show()
    }
    private fun openSheet(chart:Chart){
        val plan=PracticeSheet(chart.arrange(mode,small))
        if(plan.bars.isEmpty()){toast(ui("没有可练习的小节","No playable bars"));return}
        prefs.edit().putString("last."+entry!!.file.path,key(chart)).apply()
        menu.stop();generation++
        active=chart;sheet=plan
        showSheet()
    }

    private fun showSheet(){
        val plan=sheet!!
        loop=null
        val panel=screen().panel(1f)
        val nav=panel.strip().apply{gravity=Gravity.CENTER_VERTICAL}
        nav.chip(ui("‹  选曲","‹  Songs"),plum,38){home()}
        val title=nav.caption(entry!!.title+"   "+plan.chart.difficulty()+
            if(active?.branches!=null && !fromResult)"  ·  N" else "",16)
        title.layoutParams=LinearLayout.LayoutParams(0,-2,4f)
        val list=ListView(this).apply{
            divider=null;isFastScrollEnabled=true;selector=android.graphics.drawable.ColorDrawable(0)
        }
        nav.chip((if(english)"${plan.columns} per row" else "${plan.columns} 小节 / 行"),violet,38){
            plan.top=list.firstVisiblePosition*plan.columns
            plan.columns=when(plan.columns){4->2;2->1;else->4}
            showSheet()
        }.apply{(layoutParams as LinearLayout.LayoutParams).weight=1.4f}
        panel.addView(list,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=panel.strip().apply{gravity=Gravity.CENTER_VERTICAL}
        val range=bottom.caption("",14)
        range.layoutParams=LinearLayout.LayoutParams(0,-2,2.5f)
        fun refresh(){
            val a=plan.first+1;val b=plan.last+1
            val clip=plan.clip
            range.text=when{
                clip!=null->"${stamp(clip.first)} – ${stamp(clip.last)}"
                plan.anchor!=null->(if(english)"Bar $a   ·   Tap the end bar" else "第 $a 小节   ·   再点选终点")
                a==1 && b==plan.bars.size->(if(english)"$b bars   ·   Tap start and end" else "全曲  $b 小节   ·   点选起止小节")
                else->(if(english)"Bars $a – $b    ·    ${plan.notes().size} notes" else "第 $a – $b 小节    ·    ${plan.notes().size} 音符")
            }
        }
        val lanes=MeasureAdapter(this,plan){refresh()}
        list.adapter=lanes;list.setSelection(plan.top/plan.columns)
        bottom.chip(ui("全曲","Full song"),plum){plan.reset();lanes.notifyDataSetChanged();refresh()}
        bottom.chip(ui("手序练习","Step drill"),violet){
            plan.top=list.firstVisiblePosition*plan.columns
            val notes=plan.notes()
            if(notes.isEmpty()){toast(ui("选段内没有音符","No notes in this section"));return@chip}
            steps=StepView(this,HandSequence(notes))
            setContentView(steps)
        }
        bottom.chip(ui("音乐跟打","Play along"),coral){
            plan.top=list.firstVisiblePosition*plan.columns
            val span=plan.range()
            if(span.last<=0 || (songMs>0 && span.first>=songMs)){toast(ui("选段超出音频范围","Section outside audio"));return@chip}
            loop=span
            start(active!!)
        }
        refresh()
    }

    private fun start(chart:Chart){
        menu.stop()
        stopGame()
        if(exam==null)prefs.edit().putString("last."+entry!!.file.path,key(chart)).apply()
        active=chart
        var p:StageAudio?=null
        try{
            p=StageAudio(selected!!.second.path)
            game=Stage(this,sheet?.chart?:chart.arrange(mode,small),p,auto,rates[rateIndex]/100.0,loop)
            setContentView(game)
        }catch(e:Exception){
            p?.release()
            android.util.Log.e("Taiko","Cannot start",e)
            toast(ui("无法开始演奏","Cannot start playback"))
            if(exam!=null)danPage()
        }
    }
    fun restart(){exam?.let{beginExam(it)}?:start(active!!)}
    fun result(r:Results){
        val played=game?.playedChart()
        val usedRate=game?.usedRate==true
        stopGame()
        exam?.let{examResult(it,r);return}
        val chart=active!!
        val record=key(chart)
        val ranked=!usedRate && !free && loop==null && !auto && rateIndex==0 && mode==0 && !small && opt("mod.roll")==0
        val oldBest=opt(record)
        val improved=ranked && r.score>oldBest
        if(ranked && r.score>0)prefs.edit().putInt(record,maxOf(opt(record),r.score))
            .putInt(record+".combo",maxOf(opt(record+".combo"),r.best)).apply()
        if(ranked && r.score>0 && r.score>=oldBest){
            val grades=listOf("–","D","C","B","A","S","SS","SSS")
            if(improved || grades.indexOf(r.rating)>grades.indexOf(prefs.getString("$record.rating",null)))
                prefs.edit().putString("$record.rating",r.rating).apply()
        }
        if(ranked && r.soul>=r.clearAt){
            val k=badgeKey(entry!!,chart.difficulty())
            val tier=when{r.miss>0->1;r.ok>0->2;else->3}
            setOpt(k,maxOf(tier,opt(k)))
        }
        val mark=finishMark(listOf(r))
        if(mark!=null && !free && loop==null && !auto){
            transition(mark,selected!!.first.title,if(mark=="AP")"ALL PERFECT" else "FULL COMBO"){
                songReport(r,played,ranked,improved,oldBest)
            }
        }else songReport(r,played,ranked,improved,oldBest)
    }
    private fun songReport(r:Results,played:Chart?,ranked:Boolean,improved:Boolean,oldBest:Int){
        val record=key(active!!)
        val chart=active!!
        val heading=when{
            auto->ui("自动演奏完成","Autoplay complete")
            !ranked->ui("练习结束 · 不计纪录","Practice · Unranked")
            improved->r.grade+ui("   /   新纪录","   /   New best")
            else->r.grade
        }
        val page=screen(true).apply{orientation=LinearLayout.VERTICAL}
        val header=page.strip().apply{gravity=Gravity.CENTER_VERTICAL}
        val title=header.caption(selected!!.first.title,20)
        title.layoutParams=LinearLayout.LayoutParams(0,dp(36),1f)
        title.gravity=Gravity.START or Gravity.CENTER_VERTICAL
        title.setSingleLine();title.ellipsize=android.text.TextUtils.TruncateAt.MARQUEE
        title.isSelected=true;title.marqueeRepeatLimit=-1
        val d=chart.difficulty()
        if(!english && r.soul>=r.clearAt && r.good+r.ok>0){
            val award=Badge(this).apply{
                emblem=art.medals[when{r.miss>0->0;r.ok>0->1;else->2}]
                contentDescription=r.grade
            }
            header.addView(award,dp(144),dp(35))
            award.arrive(260,0,-12,.52f,-7f)
        }
        header.caption(d.toString(),15).apply{
            background=pill(courseColor(d.course),dp(14).toFloat())
            layoutParams=LinearLayout.LayoutParams(dp(64),dp(29)).apply{marginStart=dp(12);marginEnd=dp(8)}
        }
        header.caption(heading,14,if(improved)plum else Color.WHITE).apply{
            setPadding(dp(15),0,dp(15),0)
            background=pill(if(improved)0xffffda65.toInt() else plum,dp(14).toFloat())
            layoutParams=LinearLayout.LayoutParams(-2,dp(29))
        }
        val delta=if(oldBest>0)"    %+,d".format(r.score-oldBest) else if(r.score>0)ui("    首次","    First play") else ""
        val line=if(ranked)"BEST  %,d".format(opt(record))+delta else r.grade+"   ·   ★"+d.stars
        val report=Report(this,r,auto,line,improved)
        page.addView(report,LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(0,dp(5),0,dp(7))})
        val bar=r.sections?.let{SectionBar(this,it)}
        if(bar!=null)page.addView(bar,-1,dp(if(tablet)55 else 44))
        val nav=page.strip()
        nav.chip(ui("‹    返回选曲","‹    Songs"),plum,42){home()}
        if(bar!=null && played!=null && played.measures.isNotEmpty()){
            var selection:LongRange?=null
            val practice=nav.chip(ui("拖选分段条","Drag to select"),violet,42){
                val span=selection?:return@chip
                val plan=PracticeSheet(played)
                if(!plan.selectClip(span)){toast(ui("选段内没有音符","No notes in this section"));return@chip}
                if(songMs>0 && span.first>=songMs){toast(ui("选段超出音频范围","Section outside audio"));return@chip}
                fromResult=true;free=true;sheet=plan;loop=span
                // A demonstration should still lead to hands-on practice.
                auto=false
                start(chart)
                if(game==null)showSheet()
            }
            practice.isEnabled=false;practice.alpha=.65f
            bar.onSelection={span->
                selection=span
                practice.isEnabled=span!=null
                practice.alpha=if(span==null).65f else 1f
                practice.text=if(span==null)ui("拖选分段条","Drag to select") else ui("▶  练习选段","▶  Practice")
            }
        }
        nav.chip(ui("↻    再来一次","↻    Retry"),coral,42){restart()}
        val burst=if(r.good+r.ok>0 && (improved || r.miss==0 || r.soul>=r.clearAt)){
            Ribbons(this).also{(page.parent as FrameLayout).addView(it,-1,-1)}
        }else null
        header.arrive(dy=-14)
        nav.arrive(110)
        Tally(report,bar,burst).play()
    }
    private fun stopGame(){steps?.close();steps=null;game?.close();game=null}
    override fun onPause(){interlude?.pauseClock();steps?.pause();calibration?.pause();menu.pause();game?.pause();preview?.pause();super.onPause()}
    override fun onResume(){super.onResume();interlude?.resumeClock();steps?.resume();menu.resume();calibration?.start();preview?.resume()}
    override fun onDestroy(){calibration?.close();menu.release();endPreview();stopGame();super.onDestroy()}
    @Deprecated("Android back")
    override fun onBackPressed(){
        when{
            calibration!=null || editingPads->settings()
            steps!=null->quit()
            game!=null->game?.pause()
            interlude!=null->return
            exam!=null->danPage()
            inSettings || active!=null->home()
            browsing->modesPage()
            else->super.onBackPressed()
        }
    }
    fun leavePractice(){stopGame();home()}
    fun quit(){stopGame();if(exam!=null)danPage() else if(sheet!=null)showSheet() else home()}
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_LONG).show()
    private fun read(dir:File):Pair<Song,File>{
        val files=dir.listFiles().orEmpty()
        val tja=files.singleOrNull{it.extension.equals("tja",true)}?:error(ui("每次请选择一个 TJA","Select one TJA at a time"))
        require(tja.length()<4_000_000){ui("谱面过大","Chart too large")}
        val song=Tja.parse(tja.readBytes())
        return song to (files.singleOrNull{it.name.equals(song.wave.substringAfterLast('/'),true)}
            ?:error((if(english)"Also select ${song.wave}" else "请同时选择 ${song.wave}")))
    }
    @Deprecated("System picker")
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request!=10 || result!=RESULT_OK || data==null)return
        val uris=data.clipData?.let{clip->List(clip.itemCount){clip.getItemAt(it).uri}}?:listOfNotNull(data.data)
        toast(ui("正在导入…","Importing…"))
        thread{
            val dir=java.nio.file.Files.createTempDirectory(cacheDir.toPath(),"song").toFile()
            try{
                var left=256L*1024*1024
                fun save(name:String,input:InputStream){
                    val base=name.substringAfterLast('/').substringAfterLast('\\')
                    if(base.substringAfterLast('.').lowercase() !in listOf("tja","ogg","mp3","wav","m4a","flac","png","jpg","jpeg","webp"))return
                    val dst=File(dir,base)
                    require(dst.createNewFile()){ui("文件名重复","Duplicate filename")}
                    dst.outputStream().use{out->
                        val buf=ByteArray(32768)
                        while(true){
                            val n=input.read(buf)
                            if(n<0)break
                            left-=n;require(left>=0){ui("曲包超过 256 MB","Pack exceeds 256 MB")}
                            out.write(buf,0,n)
                        }
                    }
                }
                for(uri in uris){
                    val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                        if(it.moveToFirst())it.getString(0) else null
                    }?:error(ui("无法读取文件名","Cannot read filename"))
                    contentResolver.openInputStream(uri)!!.use{input->
                        if(name.endsWith(".zip",true)) ZipInputStream(input).use{zip->
                            var entries=0
                            while(true){
                                val e=zip.nextEntry?:break
                                require(++entries<=128){ui("曲包文件过多","Too many files in pack")}
                                if(!e.isDirectory)save(e.name,zip)
                            }
                        }else save(name,input)
                    }
                }
                read(dir)
                check(dir.renameTo(File(library,dir.name)))
                runOnUiThread{if(!isDestroyed && game==null)home(true)}
            }catch(e:Exception){dir.deleteRecursively();runOnUiThread{toast(e.message?:ui("导入失败","Import failed"))}}
        }
    }
}
