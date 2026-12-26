package dev.taiko.app

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.media.MediaPlayer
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
    private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()

    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if(android.os.Build.VERSION.SDK_INT>=30){
            window.decorView.windowInsetsController?.apply{
                systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        }
        val root=FrameLayout(this)
        root.addView(Festival(this,true))
        val title=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        val logo=ImageView(this).apply{
            setImageResource(R.drawable.festival_logo)
            scaleType=ImageView.ScaleType.FIT_CENTER
            contentDescription="Taiko"
        }
        title.addView(logo,-1,(resources.displayMetrics.heightPixels*.69f).toInt())
        logo.arrive(0,0,28,.50f,-9f)
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal)
        title.addView(progress,dp(225),dp(10))
        val hint=title.caption("正在扫描曲库",17).apply{letterSpacing=.22f}
        val pulse=android.animation.ObjectAnimator.ofFloat(hint,"alpha",1f,.42f,1f).apply{
            duration=1900;repeatCount=-1
        }
        root.addView(title)
        root.isSoundEffectsEnabled=false
        fun enter(){
            root.isClickable=false;click(true);pulse.cancel()
            title.animate().scaleX(1.12f).scaleY(1.12f).alpha(0f).setDuration(170)
                .withEndAction{if(!isFinishing && !isDestroyed)home()}.start()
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
                            hint.text=if(total==0)"扫描目录  $n" else "索引  $n / $total"
                        }
                    }}
                    runOnUiThread{
                        if(!isDestroyed && !isFinishing){
                            progress.visibility=View.INVISIBLE
                            hint.text="${library.entries.size} 曲   ·   轻触进入"
                            root.setOnClickListener{enter()}
                            if(motion())pulse.start()
                        }
                    }
                }catch(e:Exception){
                    android.util.Log.e("TaikoShelf","Startup scan",e)
                    runOnUiThread{hint.text="扫描失败 · 轻触重试";root.setOnClickListener{index()}}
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
            text=s;textSize=size.toFloat();setTextColor(color);gravity=Gravity.CENTER
            typeface=android.graphics.Typeface.DEFAULT_BOLD
            maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
        }
        addView(label,-1,-2)
        return label
    }
    private fun LinearLayout.chip(s:String,color:Int=violet,height:Int=42,f:()->Unit):TextView{
        val v=TextView(context).apply{
            text=s;gravity=Gravity.CENTER;textSize=15f;typeface=android.graphics.Typeface.DEFAULT_BOLD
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
        rank==null && star==null->"难度"
        else->star?.let{"★$it"}?:"●"
    }
    private fun difficultyDialog(levels:List<Difficulty>,apply:()->Unit){
        var c=rank
        var s=star
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(12),dp(8),dp(12),0)}
        fun render(){
            box.removeAllViews()
            box.strip().apply{
                chip("全部",if(c==null)coral else plum,38){c=null;render()}
                courses.forEach{s1->
                    chip(if(c==s1)"✓" else "●",courseColor(s1),38){c=s1;render()}.contentDescription=s1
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
            .setNeutralButton("重置"){_,_->rank=null;star=null;apply()}
            .setNegativeButton("取消",null)
            .setPositiveButton("确定"){_,_->rank=c;star=s;apply()}.show()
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
            label.text=if(uniform)"同速    ${seek.progress} BPM" else "流速    %.2f×".format(seek.progress/100.0)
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
            buttons+=tiles.chip(name,plum,74){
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
        val rateRow=box.strip()
        val sorted=rates.indices.sortedBy{rates[it]}
        rateRow.chip("−",plum){rate=sorted[(sorted.indexOf(rate)-1).coerceAtLeast(0)]
            (rateRow.getChildAt(1) as TextView).text="曲速  ${rates[rate]}%"}
        val tempo=rateRow.caption("曲速  ${rates[rate]}%",16)
        tempo.layoutParams=LinearLayout.LayoutParams(0,dp(48),4f)
        rateRow.chip("+",plum){rate=sorted[(sorted.indexOf(rate)+1).coerceAtMost(sorted.lastIndex)]
            tempo.text="曲速  ${rates[rate]}%"}
        box.strip().apply{
            chip("重置",plum){
                rate=0;tempo.text="曲速  100%";uniform=false;normal=100;bpm=180
                m=0;tiny=false;a=false;assist=false;slider();paint()
            }
            chip("确定",coral){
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
    private fun examDialog(plan:Exam){
        val lines=plan.songs.mapIndexed{i,s->"${i+1}    ${s.entry.title}  "+s.entry.levels.first{it.course==s.course}}
        val rules=plan.rules.map{it.display(emptyList())}
        AlertDialog.Builder(this).setTitle(plan.title+"   ·   魂 ${plan.gauge.red}%")
            .setMessage((lines+""+rules).joinToString("\n"))
            .setPositiveButton("开始"){_,_->beginExam(plan)}.setNegativeButton("取消",null).show()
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
        }catch(e:Exception){resetExam();toast(e.message?:"段位读取失败");home()}
    }
    private fun nextExam(){
        val (e,pair,chart)=examSongs[scores.size]
        entry=e;selected=pair
        start(chart)
    }
    private fun examResult(plan:Exam,r:Results){
        scores+=r
        val complete=scores.size==plan.songs.size
        val status=when{
            !complete->"${scores.size} / ${plan.songs.size}"
            plan.pass(scores,true)->"金合格"
            plan.pass(scores,false)->"合格"
            else->"未达标"
        }
        val row=screen()
        val left=row.panel(.39f)
        left.caption(plan.title,26)
        left.addView(Crest(this,plan.index),LinearLayout.LayoutParams(-1,0,1f))
        left.caption(status,24)
        left.chip("返回曲库",plum){home()}
        val right=row.panel(.61f)
        right.caption("魂 ${r.soul}%   /   ${plan.gauge.red}%",19)
        plan.rules.forEach{right.caption(it.display(scores),15)}
        right.addView(View(this),LinearLayout.LayoutParams(-1,0,1f))
        right.caption(if(complete)"总分  ${scores.sumOf{it.score}}" else plan.songs[scores.size].entry.title,18)
        right.chip(if(complete)"再挑战" else "下一曲",coral){if(complete)beginExam(plan) else nextExam()}
    }
    private var category=""
    private var folder=listOf<String>()
    private var special=""
    private var branchOnly=false
    private fun categoryTitle()=when{
        special.isNotEmpty()->special
        folder.isNotEmpty()->folder.last()
        category.isNotEmpty()->category
        else->"全部分类"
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
        root.addView(list,-1,dp(190))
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
            if(path.isNotEmpty())items.add("‹  上一级" to {drill(path.dropLast(1))})
            items.add(("选择  "+path.joinToString(" / ").ifBlank{"全部"}+"  ·  ${subset.size}") to {select(path=path)})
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
            items.add("全部分类    ${all.size}" to {select()})
            all.groupBy{it.group.name}.entries.sortedBy{it.value.first().group.groupOrder}.forEach{(name,tracks)->
                items.add("$name    ${tracks.size}" to {select(c=name)})
            }
            lib.specials.sorted().forEach{name->
                val n=all.count{specialMatch(name,it.query)}
                items.add("$name    $n  ·  自动匹配" to {select(theme=name)})
            }
            rows(items)
        }
        header.chip("分类",violet,36){groups()}
        header.chip("文件夹",violet,36){drill(emptyList())}
        header.chip("段位",coral,36){
            if(lib.exams.isEmpty()){toast("暂无段位");return@chip}
            rows(lib.exams.map{plan->"${plan.title}    ·    ${plan.songs.size} 曲" to {dialog.dismiss();examDialog(plan)}})
        }
        header.chip(if(branchOnly)"分支 ✓" else "分支",if(branchOnly)coral else violet,36){
            branchOnly=!branchOnly;dialog.dismiss();refresh()
        }
        groups();dialog.show()
    }
    fun home(force:Boolean=false){
        resetExam()
        menu.stop()
        selected=null;active=null;inSettings=false;loop=null
        small=opt("mod.small")==1;auto=opt("mod.auto")==1
        mode=opt("mod.mode");rateIndex=opt("mod.rate")
        val token=++generation
        val row=screen(true)
        val left=row.panel(.38f).apply{
            background=pill(0xe1261d4b.toInt(),dp(22).toFloat())
            setPadding(dp(8),dp(6),dp(8),dp(6))
        }
        left.arrive(dx=-35,dy=0)
        val right=row.panel(.62f)
        val nav=right.strip()
        val picker=nav.chip(categoryTitle(),plum,38){}
        picker.setSingleLine();picker.ellipsize=android.text.TextUtils.TruncateAt.END
        picker.isEnabled=false
        (picker.layoutParams as LinearLayout.LayoutParams).weight=1.9f
        val favFilter=nav.chip("收藏",if(favoritesOnly)coral else plum,38){
            favoritesOnly=!favoritesOnly;scrollIndex=0;home()
        }
        favFilter.isSelected=favoritesOnly
        nav.chip(listOf("曲名","BPM ↓","最新","原顺序")[sortMode],plum,38){
            sortMode=(sortMode+1)%4;scrollIndex=0;home()
        }
        nav.icon("设置",Color.WHITE){menu.stop();generation++;settings()}
        val top=right.strip()
        val field=EditText(this).apply{
            hint="搜索曲目、作者…";setHintTextColor(0xff807593.toInt())
            setTextColor(plum);setSingleLine();textSize=15f;setText(search)
            setPadding(dp(14),0,dp(10),0);background=pill(Color.WHITE,dp(24).toFloat())
            imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_DONE or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
        }
        top.addView(field,LinearLayout.LayoutParams(0,dp(42),3.2f).apply{topMargin=dp(3)})
        val difficulty=top.chip(filterTitle(),rank?.let{courseColor(it)}?:if(star!=null)coral else plum){}
        val random=IconButton(this,"随机选曲",Color.WHITE).apply{
            background=pill(violet,dp(22).toFloat());isEnabled=false
        }
        top.addView(random,LinearLayout.LayoutParams(dp(48),dp(42)).apply{topMargin=dp(3)})
        top.icon("刷新",plum){home(true)}
        top.icon("导入",coral){launchPicker()}
        nav.arrive(30,0,-14);top.arrive(60,14,0)
        val status=right.caption("正在读取曲库…",13)
        val songs=GridView(this).apply{
            isFastScrollEnabled=true
            numColumns=2;horizontalSpacing=dp(6);verticalSpacing=dp(5)
            selector=android.graphics.drawable.ColorDrawable(0)
        }
        right.addView(songs,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=dp(7)})
        songs.arrive(80,28,0)
        var all=listOf<Entry>()
        var filtered=all
        var errors=listOf<String>()
        var previewId=0
        val adapter=object:BaseAdapter(){
            override fun getCount()=filtered.size
            override fun getItem(i:Int)=filtered[i]
            override fun getItemId(i:Int)=i.toLong()
            override fun getView(i:Int,recycled:View?,parent:ViewGroup):View{
                val e=getItem(i)
                return (recycled as? TextView ?: TextView(this@MainActivity)).apply{
                    layoutParams=AbsListView.LayoutParams(-1,dp(46))
                    setPadding(dp(10),0,dp(6),0);gravity=Gravity.CENTER_VERTICAL
                    val on=e.file.path==remembered
                    background=pill(if(on)0xffffdc69.toInt() else 0xfaffffff.toInt(),dp(18).toFloat())
                    textSize=13f;setTextColor(plum);typeface=android.graphics.Typeface.DEFAULT_BOLD
                    maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
                    val title=android.text.TextUtils.ellipsize(e.title,paint,(parent.width*.5f-dp(48)).coerceAtLeast(60f),android.text.TextUtils.TruncateAt.END)
                    val fav=favorite(e)
                    val line=android.text.SpannableStringBuilder((if(fav)"\uFFFC  " else if(e.branched)"⑂  " else if(on)"▶  " else "♪  ")+title+"\n")
                    if(fav){
                        val mark=Mark("已收藏",0xffe47c11.toInt()).apply{setBounds(0,0,dp(14),dp(14))}
                        line.setSpan(android.text.style.ImageSpan(mark),0,1,33)
                    }
                    val from=line.length
                    e.levels.forEach{d->
                        val start=line.length
                        line.append(d.toString()+medal(e,d))
                        val color=when(d.course){
                            "简"->0xff087760.toInt();"普"->0xff1358a4.toInt();"难"->0xff994510.toInt()
                            "鬼"->0xffbe154b.toInt();else->plum
                        }
                        line.setSpan(android.text.style.ForegroundColorSpan(color),start,line.length,33)
                        line.append(" ")
                    }
                    line.setSpan(android.text.style.RelativeSizeSpan(if(e.levels.size>=5).83f else .92f),from,line.length,33)
                    text=line
                }
            }
        }
        songs.adapter=adapter
        lateinit var refreshList:()->Unit
        fun select(e:Entry?,listen:Boolean){
            val id=++previewId
            if(entry?.file!=e?.file){menu.stop();loop=null}
            entry=e;selected=null;songMs=0
            left.removeAllViews()
            if(e==null){
                menu.stop()
                left.caption("暂无匹配歌曲",16).layoutParams=LinearLayout.LayoutParams(-1,-1)
                return
            }
            remembered=e.file.path
            val header=left.strip().apply{gravity=Gravity.CENTER_VERTICAL}
            val title=header.caption(e.title,18)
            title.layoutParams=LinearLayout.LayoutParams(0,dp(41),1f)
            title.setSingleLine();title.ellipsize=android.text.TextUtils.TruncateAt.MARQUEE
            title.isSelected=true;title.marqueeRepeatLimit=-1
            val saved=favorite(e)
            val favoriteButton=if(saved)Badge(this).apply{
                emblem=art.rank("STAR");contentDescription="已收藏";pressFeedback()
            }else IconButton(this,"收藏",Color.WHITE)
            header.addView(favoriteButton.apply{
                isSoundEffectsEnabled=false
                setOnClickListener{
                    click();setOpt("fav."+e.file.path,if(saved)0 else 1)
                    if(favoritesOnly)refreshList() else {select(e,false);adapter.notifyDataSetChanged()}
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
                val options=listOfNotNull(speed,if(small)"小" else null,modes[mode].takeIf{mode!=0},
                    if(auto)"AUTO" else null,if(opt("mod.roll")==1)"自动连打" else null,
                    if(rateIndex!=0)"${rates[rateIndex]}%" else null)
                flags.text=loop?.let{"${stamp(it.first)} – ${stamp(it.last)}"}?:options.joinToString("  ·  ")
                controls.removeAllViews()
                controls.chip("MOD",if(options.size>1 || uniform)violet else plum,44){mods{refresh()}}
                controls.icon("循环",if(loop==null)plum else violet){loopDialog{refresh()}}
                val play=controls.chip(if(loop==null)"▶  开始" else "▶  循环",coral,44){
                    chosen?.let{
                        scrollIndex=songs.firstVisiblePosition.coerceAtLeast(0)
                        start(it)
                    }
                }
                (play.layoutParams as LinearLayout.LayoutParams).weight=1.55f
                play.isEnabled=chosen!=null;play.alpha=if(chosen==null).4f else 1f
            }
            fun pick(chart:Chart){
                chosen=chart
                val record=key(chart)
                val previous=record.replaceFirst("ac16.","record.")
                best.text=when{
                    prefs.contains(record)->"BEST   %,d".format(opt(record))
                    prefs.contains(previous)->"旧版   %,d".format(opt(previous))
                    else->"BEST   —"
                }
                val rankName=prefs.getString("$record.rating",null)
                grade.emblem=art.rank(rankName);grade.contentDescription=rankName?:"暂无评级"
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
                        if(pair==null){best.text="读取失败";return@runOnUiThread}
                        selected=pair;songMs=length
                        val charts=pair.first.charts.sortedBy{courses.indexOf(it.difficulty().course)}
                        val last=prefs.getString("last."+e.file.path,null)
                        val matches=charts.filter{it.difficulty().matches(rank,star)}.ifEmpty{charts}
                        for(chart in charts){
                            val d=chart.difficulty()
                            val medal=medal(e,d)
                            levels.chip("$d"+if(medal.isEmpty())"" else "\n$medal",courseColor(d.course),46){
                                prefs.edit().putString("last."+e.file.path,key(chart)).apply()
                                pick(chart);levels.getChildAt(charts.indexOf(chart))?.pop()
                            }.apply{
                                tag=chart;textSize=if(medal.isEmpty())15f else 13f
                                contentDescription=d.course+text.toString()
                                arrive((levels.childCount-1)*24L,0,10,.88f)
                            }
                        }
                        pick(matches.firstOrNull{key(it)==last}?:matches.first())
                        if(listen && hasWindowFocus())menu.demo(pair.second,pair.first.demoMs)
                    }
                }
            },45)
        }
        fun filter(){
            picker.text=categoryTitle()+if(branchOnly)" · 分支" else ""
            val matches=all.filter{
                (category.isEmpty() || category==it.group.name) &&
                (special.isEmpty() || specialMatch(special,it.query)) &&
                (folder.isEmpty() || it.group.folders.take(folder.size)==folder) &&
                (!branchOnly || it.branched) && (!favoritesOnly || favorite(it)) && it.query.contains(search,true) && it.levels.any{d->d.matches(rank,star)}}
            filtered=when(sortMode){
                1->matches.sortedByDescending{it.bpm.toDoubleOrNull()?:0.0}
                2->matches.sortedByDescending{it.modified}
                3->matches.sortedWith(compareBy({it.group.groupOrder},{it.group.order},{it.title}))
                else->matches
            }
            val e=filtered.find{it.file.path==remembered}?:filtered.firstOrNull()
            if(e!=null)remembered=e.file.path
            random.isEnabled=filtered.isNotEmpty()
            random.alpha=if(random.isEnabled)1f else .4f
            select(e,false);adapter.notifyDataSetChanged()
            status.text="曲库   ${filtered.size} / ${all.size}"+if(errors.isEmpty())"" else "    ${errors.size} 个错误 · 查看"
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
        status.setOnClickListener{if(errors.isNotEmpty())AlertDialog.Builder(this).setTitle("扫描异常 · ${errors.size}").setItems(errors.toTypedArray()){_,i->AlertDialog.Builder(this).setMessage(errors[i]).show()}.show()}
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
            override fun afterTextChanged(s:android.text.Editable?){search=s.toString().trim();scrollIndex=0;filter();songs.setSelection(0)}
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){}
        })
        thread{
            val result=shelf.scan(force){n,total->
                runOnUiThread{if(token==generation && !isDestroyed)status.text="索引   $n / $total"}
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
        tools.caption("自动校准",20)
        tools.chip("‹  设置",plum){settings()}
        tools.chip("重测",violet){calibrate()}
        val panel=row.panel(.76f)
        lateinit var meter:Calibration
        val apply=tools.chip("应用",coral){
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
        val nav=row.panel(.24f)
        nav.arrive(dx=-22,dy=0)
        nav.caption("演奏设置",20)
        nav.chip("‹  返回曲库",coral){home()}
        nav.chip("鼓面编辑",plum){editingPads=true;setContentView(EditPads(this))}
        nav.chip("试打鼓声",plum){audition()}
        nav.chip("自动校准",violet){calibrate()}
        fun LinearLayout.toggle(key:String,name:String){
            chip(name,if(opt(key,1)==1)coral else plum,39){
                setOpt(key,1-opt(key,1));settings()
            }
        }
        nav.strip().apply{toggle("fps","FPS");toggle("flight","飞出")}
        nav.strip().apply{toggle("clicks","按键");toggle("demo","试听")}
        fun column(title:String):LinearLayout{
            val pane=row.panel(.38f)
            pane.arrive(row.childCount*34L)
            pane.caption(title,18)
            val col=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            pane.addView(ScrollView(this).apply{addView(col)})
            return col
        }
        fun LinearLayout.slider(label:String,key:String,start:Int,end:Int,default:Int,unit:String){
            val card=LinearLayout(context).apply{
                orientation=LinearLayout.VERTICAL
                background=pill(0xf7ffffff.toInt(),dp(12).toFloat())
            }
            addView(card,LinearLayout.LayoutParams(-1,dp(58)).apply{topMargin=dp(4)})
            val caption=card.caption("",13,plum)
            val controls=card.strip()
            val seek=SeekBar(context).apply{
                min=start;max=end;progress=opt(key,default)
                progressTintList=android.content.res.ColorStateList.valueOf(violet)
                thumbTintList=android.content.res.ColorStateList.valueOf(coral)
            }
            fun adjust(sign:Int){
                controls.addView(TextView(context).apply{
                    text=if(sign<0)"−" else "+"
                    gravity=Gravity.CENTER;textSize=21f;setTextColor(plum)
                    setOnClickListener{click();seek.progress+=sign}
                },dp(40),dp(38))
            }
            adjust(-1)
            controls.addView(seek,LinearLayout.LayoutParams(0,dp(38),1f))
            adjust(1)
            fun update(n:Int){caption.text="$label    $n$unit"}
            update(seek.progress)
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){
                    update(n);prefs.edit().putInt(key,n).apply()
                }
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
            })
        }
        column("声音与操作").apply{
            toggle("motion","增强动效")
            strip().apply{
                chip(if(opt("classic")==0)"木胴鼓" else "电子鼓",plum,36){
                    prefs.edit().putInt("classic",1-opt("classic")).apply();settings()
                }
                chip(listOf("双鼓","单鼓","四分区")[opt("layout")],plum,36){
                    prefs.edit().putInt("layout",(opt("layout")+1)%3).apply();settings()
                }
            }
            slider("鼓声音量","drumVolume",0,100,100,"%")
            slider("音乐音量","musicVolume",0,100,65,"%")
            slider("咚区域比例","ratio",25,90,62,"%")
            slider("音符流速","speed",25,400,100,"%")
        }
        column("时间校准").apply{
            slider("自动鼓声提前","lead",-100,200,25," ms")
            slider("全局偏移","offset",-300,300,0," ms")
            slider("判定偏移","judge",-500,500,0," ms")
            slider("画面偏移","visual",-500,500,0," ms")
            caption("偏移正值延后 · 鼓声提前量反向",12)
            caption("拖动粗调，点 ± 微调 1 ms",12)
        }
    }
    private val rates=listOf(100,75,50,85,90,110,125,150)
    private var rateIndex=0
    private var mode=0
    private val modes=listOf("原谱","翻转","随机")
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
                    text=if(center)"咚" else "咔"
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
        AlertDialog.Builder(this).setTitle("试听鼓声").setView(v).setPositiveButton("完成",null)
            .setOnDismissListener{endPreview()}.show()
    }
    private fun key(chart:Chart):String{
        val file=entry!!.file
        val id=if(file.path.startsWith(filesDir.path+"/"))file.parentFile!!.name else file.path
        return "ac16.$id.${chart.name}.${chart.level}"
    }
    private fun stamp(ms:Long)="%02d:%02d.%d".format(ms/60000,ms/1000%60,ms/100%10)
    private fun loopDialog(refresh:()->Unit){
        if(songMs<1200){toast("音频太短或时长未知");return}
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
        AlertDialog.Builder(this).setTitle("选段练习   ·   上方起点，下方终点").setView(panel)
            .setPositiveButton("开启循环"){_,_->loop=a.progress*100L..b.progress*100L;refresh()}
            .setNegativeButton("取消",null).setNeutralButton("关闭循环"){_,_->loop=null;refresh()}.show()
    }
    private fun start(chart:Chart){
        menu.stop()
        stopGame()
        if(exam==null)prefs.edit().putString("last."+entry!!.file.path,key(chart)).apply()
        active=chart
        val p=MediaPlayer()
        try{
            p.setDataSource(selected!!.second.path)
            p.prepare()
            game=Stage(this,chart.arrange(mode,small),p,auto,rates[rateIndex]/100.0,loop)
            setContentView(game)
        }catch(e:Exception){
            p.release()
            android.util.Log.e("Taiko","Cannot start",e)
            toast("无法开始演奏")
        }
    }
    fun restart(){exam?.let{beginExam(it)}?:start(active!!)}
    fun result(r:Results){
        stopGame()
        exam?.let{examResult(it,r);return}
        val chart=active!!
        val record=key(chart)
        val ranked=loop==null && !auto && rateIndex==0 && mode==0 && !small && opt("mod.roll")==0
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
        val heading=when{
            auto->"自动演奏完成"
            !ranked->"练习结束 · 不计纪录"
            improved->r.grade+"   /   新纪录"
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
        if(r.soul>=r.clearAt && r.good+r.ok>0){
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
        val delta=if(oldBest>0)"    %+,d".format(r.score-oldBest) else if(r.score>0)"    首次" else ""
        val line=if(ranked)"BEST  %,d".format(opt(record))+delta else r.grade+"   ·   ★"+d.stars
        val report=Report(this,r,auto,line,improved)
        page.addView(report,LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(0,dp(5),0,dp(7))})
        val bar=r.sections?.let{SectionBar(this,it)}
        if(bar!=null)page.addView(bar,-1,dp(44))
        val nav=page.strip()
        nav.chip("‹    返回选曲",plum,42){home()}
        nav.chip("↻    再来一次",coral,42){restart()}
        val burst=if(r.good+r.ok>0 && (improved || r.miss==0 || r.soul>=r.clearAt)){
            Ribbons(this).also{(page.parent as FrameLayout).addView(it,-1,-1)}
        }else null
        header.arrive(dy=-14)
        nav.arrive(110)
        Tally(report,bar,burst).play()
    }
    private fun stopGame(){game?.close();game=null}
    override fun onPause(){calibration?.pause();menu.pause();game?.pause();preview?.pause();super.onPause()}
    override fun onResume(){super.onResume();menu.resume();calibration?.start();preview?.resume()}
    override fun onDestroy(){calibration?.close();menu.release();endPreview();stopGame();super.onDestroy()}
    @Deprecated("Android back")
    override fun onBackPressed(){
        if(calibration!=null || editingPads)settings() else if(game!=null){game?.pause()}else if(inSettings || active!=null) home() else super.onBackPressed()
    }
    fun quit(){stopGame();home()}
    private fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_LONG).show()
    private fun read(dir:File):Pair<Song,File>{
        val files=dir.listFiles().orEmpty()
        val tja=files.singleOrNull{it.extension.equals("tja",true)}?:error("每次请选择一个 TJA")
        require(tja.length()<4_000_000){"谱面过大"}
        val song=Tja.parse(tja.readBytes())
        return song to (files.singleOrNull{it.name.equals(song.wave.substringAfterLast('/'),true)}
            ?:error("请同时选择 ${song.wave}"))
    }
    @Deprecated("System picker")
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request!=10 || result!=RESULT_OK || data==null)return
        val uris=data.clipData?.let{clip->List(clip.itemCount){clip.getItemAt(it).uri}}?:listOfNotNull(data.data)
        toast("正在导入…")
        thread{
            val dir=java.nio.file.Files.createTempDirectory(cacheDir.toPath(),"song").toFile()
            try{
                var left=256L*1024*1024
                fun save(name:String,input:InputStream){
                    val base=name.substringAfterLast('/').substringAfterLast('\\')
                    if(base.substringAfterLast('.').lowercase() !in listOf("tja","ogg","mp3","wav","m4a","flac","png","jpg","jpeg","webp"))return
                    val dst=File(dir,base)
                    require(dst.createNewFile()){"文件名重复"}
                    dst.outputStream().use{out->
                        val buf=ByteArray(32768)
                        while(true){
                            val n=input.read(buf)
                            if(n<0)break
                            left-=n;require(left>=0){"曲包超过 256 MB"}
                            out.write(buf,0,n)
                        }
                    }
                }
                for(uri in uris){
                    val name=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
                        if(it.moveToFirst())it.getString(0) else null
                    }?:error("无法读取文件名")
                    contentResolver.openInputStream(uri)!!.use{input->
                        if(name.endsWith(".zip",true)) ZipInputStream(input).use{zip->
                            var entries=0
                            while(true){
                                val e=zip.nextEntry?:break
                                require(++entries<=128){"曲包文件过多"}
                                if(!e.isDirectory)save(e.name,zip)
                            }
                        }else save(name,input)
                    }
                }
                read(dir)
                check(dir.renameTo(File(library,dir.name)))
                runOnUiThread{if(!isDestroyed && game==null)home(true)}
            }catch(e:Exception){dir.deleteRecursively();runOnUiThread{toast(e.message?:"导入失败")}}
        }
    }
}
