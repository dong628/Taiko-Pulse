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
        closeDrawer=null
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
    private fun tray(anchor:View,box:LinearLayout,width:Int):PopupWindow{
        val margin=dp(8)
        val root=anchor.rootView
        val w=minOf(dp(width),root.width-margin*2)
        box.orientation=LinearLayout.VERTICAL
        box.setPadding(margin,margin,margin,margin)
        val scroll=ScrollView(this).apply{
            background=pill(0xfa211a42.toInt(),dp(19).toFloat())
            clipToOutline=true
            addView(box)
        }
        scroll.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(root.height-2*margin,View.MeasureSpec.AT_MOST))
        val xy=IntArray(2)
        anchor.getLocationInWindow(xy)
        val x=xy[0].coerceIn(margin,root.width-w-margin)
        val y=(if(xy[1]>root.height/2)xy[1]-scroll.measuredHeight-margin else xy[1]+anchor.height+margin)
            .coerceIn(margin,root.height-scroll.measuredHeight-margin)
        return PopupWindow(scroll,w,scroll.measuredHeight,true).apply{
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable=true
            elevation=dp(8).toFloat()
            showAtLocation(root,Gravity.TOP or Gravity.LEFT,x,y)
            box.arrive(0,0,if(y<xy[1])12 else -12,.93f)
        }
    }
    private fun LinearLayout.icon(name:String,color:Int,f:()->Unit){
        addView(IconButton(context,name,if(color==Color.WHITE)plum else Color.WHITE).apply{
            background=pill(color,dp(22).toFloat());isSoundEffectsEnabled=false
            setOnClickListener{click();f()}
        },LinearLayout.LayoutParams(dp(54),dp(42)).apply{setMargins(dp(3),dp(3),dp(3),dp(3))})
    }
    private fun mods(anchor:View,refresh:()->Unit){
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val scrolls=listOf(25,50,75,100,125,150,175,200,250,300,350,400)
        var normal=opt("speed",100)
        var uniform=opt("mod.uniform")==1
        var assist=opt("mod.roll")==1
        var okLife=LifeChallenge.limit(opt(LifeChallenge.OK_KEY))
        var missLife=LifeChallenge.limit(opt(LifeChallenge.MISS_KEY))
        var strict=opt(TimingWindows.KEY)==1
        var action=LifeAction.from(opt(LifeAction.KEY))
        val names=listOf("流速","曲速","同速","小音符","翻转","随机","自动","自动连打","可血条","不可血条","严判",action.icon)
        val buttons=mutableListOf<TextView>()
        fun update(){
            val lifeEnabled=okLife>0 || missLife>0
            val flags=listOf(normal!=100,rateIndex!=0,uniform,small,mode==1,mode==2,auto,assist,okLife>0,missLife>0,strict,lifeEnabled)

            buttons.forEachIndexed{i,v->
                val label=iconLabel(if(i==11)action.icon else names[i])
                if(i==11){
                    v.isEnabled=lifeEnabled
                    v.alpha=if(lifeEnabled)1f else .4f
                }
                if(i==10 || i==11){
                    val icon=if(i==10)Mark("严判",Color.WHITE,strict) else Mark(action.icon,Color.WHITE)
                    icon.setBounds(0,0,dp(26),dp(26))
                    v.setCompoundDrawables(null,icon,null,null)
                }
                v.text=when(i){
                    0->"%.2f×".format(normal/100.0)
                    1->"${rates[rateIndex]}%"
                    8,9->{
                        val hp=if(i==8)okLife else missLife
                        if(hp==0)label else (if(i==8)ui("可","OK") else ui("不可","Miss"))+" $hp"
                    }
                    else->label
                }
                v.contentDescription=when(i){
                    0,1,8,9->"$label ${v.text}"
                    11->ui("血量耗尽","Zero HP")+" · "+label
                    else->label
                }
                v.isSelected=flags[i]
                v.background=pill(if(flags[i])violet else plum,dp(13).toFloat()).apply{
                    if(flags[i])setStroke(dp(2),honey)
                }
            }
        }
        fun save(){
            prefs.edit().putInt("mod.small",if(small)1 else 0).putInt("mod.auto",if(auto)1 else 0)
                .putInt("mod.roll",if(assist)1 else 0).putInt("mod.mode",mode).putInt("mod.rate",rateIndex)
                .putInt("speed",normal).putInt("mod.uniform",if(uniform)1 else 0)
                .putInt(TimingWindows.KEY,if(strict)1 else 0).putInt(LifeAction.KEY,action.ordinal)
                .putInt(LifeChallenge.OK_KEY,okLife).putInt(LifeChallenge.MISS_KEY,missLife).apply()
            update()
        }
        fun cycle(values:List<Int>,value:Int,reverse:Boolean)=if(reverse)
            values.lastOrNull{it<value}?:values.last() else values.firstOrNull{it>value}?:values.first()
        fun adjust(i:Int,reverse:Boolean=false){
            when(i){
                0->normal=cycle(scrolls,normal,reverse)
                1->rateIndex=rates.indexOf(cycle(rates.sorted(),rates[rateIndex],reverse))
                2->uniform=!uniform
                3->small=!small
                4,5->mode=if(mode==i-3)0 else i-3
                6->auto=!auto
                7->assist=!assist
                8->okLife=cycle(LifeChallenge.presets,okLife,reverse)
                9->missLife=cycle(LifeChallenge.presets,missLife,reverse)
                10->strict=!strict
                11->action=LifeAction.entries[Math.floorMod(action.ordinal+if(reverse)-1 else 1,LifeAction.entries.size)]
            }
            save();buttons[i].pop()
        }
        // Group strict timing with the two HP limits and their shared action.
        val rows=listOf(listOf(0,1,2,3),listOf(4,5,6,7),listOf(8,9,10,11))
        for(indices in rows){
            val row=box.strip()
            for(i in indices){
                buttons+=row.chip("",plum,57){adjust(i)}.apply{
                    setPadding(0,dp(5),0,dp(3));textSize=sp(12);maxLines=1
                    if(i<10)setCompoundDrawables(null,Mark(names[i],Color.WHITE).apply{setBounds(0,0,dp(26),dp(26))},null,null)
                    if(i<2 || i==8 || i==9 || i==11)setOnLongClickListener{click();adjust(i,true);true}
                }
            }
        }
        lateinit var popup:PopupWindow
        box.strip().apply{
            chip(ui("重置","Reset"),plum,36){
                uniform=false;normal=100;mode=0;small=false;auto=false;assist=false;rateIndex=0;okLife=0;missLife=0
                strict=false;action=LifeAction.RETRY;save()
            }
            chip(ui("完成","Done"),coral,36){popup.dismiss()}
        }
        update()
        popup=tray(anchor,box,328)
        popup.setOnDismissListener{if(anchor.isAttachedToWindow)refresh()}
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
    private var profileBack:(()->Unit)?=null
    private val playerName get()=prefs.getString("profile.name",null)?: "Player"
    private fun equipped(plans:List<Exam>):Exam?{
        val key=prefs.getString("profile.badge",null)?:return null
        return plans.firstOrNull{it.recordKey==key && opt(key)>0}
    }
    private fun editPlayer(){
        val field=EditText(this).apply{
            setSingleLine();setText(playerName);selectAll()
            filters=arrayOf(android.text.InputFilter.LengthFilter(20))
        }
        AlertDialog.Builder(this).setTitle(ui("用户名","Player name")).setView(field)
            .setNegativeButton(ui("取消","Cancel"),null)
            .setPositiveButton(ui("保存","Save")){_,_->
                val name=field.text.toString().trim()
                if(name.isNotBlank()){
                    prefs.edit().putString("profile.name",name).apply()
                    profile()
                }
            }.show()
    }
    private fun savedPlate(plan:Exam,compact:Boolean=false)=DanPlate(this,plan.title,opt(plan.recordKey),opt(plan.recordKey+".mark"),compact)
    private fun chooseBadge(plans:List<Exam>){
        val earned=plans.filter{opt(it.recordKey)>0}
        if(earned.isEmpty()){toast(ui("通过段位挑战后可佩戴徽章","Pass a Dan course to unlock a badge"));return}
        val items=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val dialog=Dialog(this)
        fun choose(key:String?){
            prefs.edit().putString("profile.badge",key).apply()
            dialog.dismiss();profile()
        }
        items.chip(ui("不佩戴","None"),plum){choose(null)}
        earned.forEach{plan->
            items.addView(savedPlate(plan).apply{
                setOnClickListener{click();choose(plan.recordKey)}
            },-1,dp(75))
        }
        dialog.setContentView(ScrollView(this).apply{addView(items);setBackgroundColor(plum)})
        dialog.window?.setLayout(dp(230),-2)
        dialog.show()
    }
    private fun profile(){
        val library=shelf.scan(false){_,_->}
        val badge=equipped(library.exams)
        val stats=PlayerStats()
        val records=prefs.all
        library.entries.forEach{e->e.levels.distinct().forEach{d->
            stats.add(d,records[badgeKey(e,d)] as? Int ?: 0)
        }}
        val row=screen(true)
        val left=row.panel(.32f).apply{
            background=surface(0xff553e9d.toInt(),0xff1c1944.toInt(),dp(22).toFloat())
            setPadding(dp(8),dp(10),dp(8),dp(8))
        }
        left.caption("TAIKO   /   LOCAL",12,aqua)
        left.caption(playerName,23)
        val plate=if(badge==null)Crest(this,249,"P") else savedPlate(badge)
        left.addView(plate,LinearLayout.LayoutParams(-1,0,1f))
        plate.arrive(80,0,0,.7f)
        left.chip(ui("修改用户名","Edit name"),plum,36){editPlayer()}
        left.chip(ui("段位徽章","Dan badge"),violet,36){chooseBadge(library.exams)}
        left.chip(ui("‹  返回","‹  Back"),coral,37){closeProfile()}
        val right=row.panel(.68f).apply{
            background=surface(0xff302460.toInt(),0xff151331.toInt(),dp(22).toFloat())
            setPadding(dp(10),dp(7),dp(10),dp(4))
        }
        val board=PlayerPanels(this)
        fun show(course:String?){
            right.removeAllViews()
            if(course==null)right.caption(ui("演奏统计","Play stats"),19)
            else right.chip("‹   "+fullCourse(course),courseColor(course),33){show(null)}
            board.stats(right,ui("难度","Level"),null)
            val table=right.scrolling()
            if(course==null){
                for(c in courses)board.stats(table,fullCourse(c),stats.byCourse.getValue(c),courseColor(c)){show(c)}
                board.stats(table,ui("总计","Total"),stats.total,violet)
            }else{
                stats.byLevel.filterKeys{it.course==course}.entries.sortedBy{it.key.stars.toDoubleOrNull()?:99.0}
                    .forEach{(d,n)->board.stats(table,d.toString(),n,courseColor(course))}
            }
            table.arrive(dx=14,dy=0)
        }
        show(null)
    }
    private fun closeProfile(){
        val back=profileBack
        profileBack=null
        back?.invoke()
    }
    private var picked:Exam?=null
    private val teal=0xff107f88.toInt()
    private fun danPage(){
        resetExam();active=null;selected=null;sheet=null;free=false;loop=null
        generation++;browsing=true
        menu.enter()
        val plans=shelf.scan(false){_,_->}.exams
        val row=screen(true)
        val left=row.panel(.30f).apply{
            background=surface(0xff392968.toInt(),0xff191536.toInt(),dp(22).toFloat())
            setPadding(dp(5),dp(6),dp(5),dp(6))
        }
        left.chip(ui("‹   段位道场","‹   Dan"),teal,38){modesPage()}
        val list=left.scrolling()
        val right=row.panel(.70f).apply{
            background=surface(0xff302460.toInt(),0xff191536.toInt(),dp(22).toFloat())
            setPadding(dp(12),dp(9),dp(12),dp(8))
        }
        if(plans.isEmpty()){right.caption(ui("暂无可用段位","No Dan courses found"),21);return}
        val buttons=mutableListOf<DanPlate>()
        fun show(plan:Exam){
            picked=plan
            buttons.forEachIndexed{i,v->
                val selected=plans[i]==plan
                v.background=if(selected)surface(teal,0xff2258a3.toInt(),dp(13).toFloat())
                    else pill(0x1affffff,dp(13).toFloat())
                v.alpha=if(selected)1f else .85f
            }
            right.removeAllViews()
            val board=PlayerPanels(this)
            val top=board.line(right,40)
            board.cell(top,"DAN   /   %02d".format(plans.indexOf(plan)+1),1f,aqua,13)
            top.addView(savedPlate(plan,true),LinearLayout.LayoutParams(0,-1,1.4f))
            board.cell(top,"× ${plan.songs.size}   "+ui("曲","Tracks"),1f,Color.WHITE,13)
            val body=right.scrolling()
            board.course(body,plan)
            right.chip(ui("开始挑战","Start challenge"),coral,38){beginExam(plan)}
            body.arrive(dx=18,dy=0)
        }
        plans.forEach{plan->
            val badge=savedPlate(plan).apply{
                setOnClickListener{click();show(plan)}
                pressFeedback()
            }
            buttons+=badge
            list.addView(badge,LinearLayout.LayoutParams(-1,dp(45)).apply{
                setMargins(dp(12),dp(2),dp(12),dp(5))
            })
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
        if(tier>0 && mark!=null)setOpt(key+".mark",maxOf(opt(key+".mark"),if(mark=="AP")2 else 1))
        if(mark!=null)transition(mark,plan.title,if(mark=="AP")ui("全曲全良","ALL PERFECT") else ui("全曲全连","FULL COMBO")){danReport(plan,tier)}
        else danReport(plan,tier)
    }
    private fun danReport(plan:Exam,tier:Int){
        val row=screen(true)
        val left=row.panel(.33f).apply{
            background=surface(if(tier==2)0xff974633.toInt() else 0xff4b368e.toInt(),0xff211941.toInt(),dp(22).toFloat())
            setPadding(dp(9),dp(10),dp(9),dp(8))
        }
        left.caption(playerName,15,aqua)
        val plate=DanPlate(this,plan.title,tier,when(finishMark(scores)){"AP"->2;"FC"->1;else->0})
        left.addView(plate,LinearLayout.LayoutParams(-1,0,1f))
        plate.arrive(80,0,0,.55f,-6f)
        if(tier==0)left.caption(ui("不合格","Failed"),24,Color.WHITE)
        left.caption("%,d".format(scores.sumOf{it.score}),26,honey)
        if(tier>0){
            val wear=left.chip(ui("佩戴徽章","Equip badge"),violet,34){}
            fun refresh(){
                wear.isSelected=prefs.getString("profile.badge",null)==plan.recordKey
                wear.text=if(wear.isSelected)ui("✓ 已佩戴","✓ Equipped") else ui("佩戴徽章","Equip badge")
            }
            refresh()
            wear.setOnClickListener{
                click();prefs.edit().putString("profile.badge",if(wear.isSelected)null else plan.recordKey).apply()
                refresh()
            }
        }
        left.chip(ui("返回道场","Back to Dan"),plum,36){danPage()}
        val right=row.panel(.67f).apply{
            background=surface(0xff302460.toInt(),0xff171436.toInt(),dp(22).toFloat())
            setPadding(dp(10),dp(9),dp(10),dp(6))
        }
        PlayerPanels(this).course(right.scrolling(),plan,scores)
        right.chip(ui("再挑战","Retry"),coral,38){beginExam(plan)}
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
    private val sortNames get()=listOf(ui("曲名","Title"),"BPM ↓",ui("分数 ↓","Score ↓"),ui("最新","Latest"),ui("原顺序","Default"))
    private var closeDrawer:(()->Unit)?=null
    private fun libraryDrawer(root:FrameLayout,lib:Library,count:Int,refresh:()->Int){
        val all=lib.entries
        val levels=all.flatMap{it.levels}.distinct()
        val stars=((1..10).map{it.toString()}+levels.map{it.stars}).distinct().sortedBy{it.toDoubleOrNull()?:99.0}
        var tab=0
        var browse=folder
        if(closeDrawer!=null)return
        val width=(root.width*.35f).toInt().coerceAtLeast(minOf(dp(246),root.width/2))
        val overlay=FrameLayout(this)
        val shade=View(this).apply{setBackgroundColor(0x99090022.toInt())}
        overlay.addView(shade,-1,-1)
        val panel=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;isClickable=true
            background=surface(0xff443379.toInt(),0xff191537.toInt(),dp(16).toFloat())
            setPadding(dp(9),dp(9),dp(9),dp(8))
        }
        overlay.addView(panel,FrameLayout.LayoutParams(width,-1,Gravity.RIGHT))
        // Use the same full-bleed parent as Festival. A separate popup window
        // can be inset by the landscape display cutout on the left.
        val duration=if(motion())175L else 0L
        var closing=false
        fun close(){
            if(closing)return
            closing=true
            shade.animate().alpha(0f).setDuration(duration)
            panel.animate().translationX(width.toFloat()).setDuration(duration).withEndAction{root.removeView(overlay);closeDrawer=null}.start()
        }
        shade.setOnClickListener{close()}
        val tabs=panel.strip()
        val body=panel.scrolling()
        (body.parent as ScrollView).isVerticalScrollBarEnabled=false
        val bottom=panel.strip()
        var pulse:String?=null
        lateinit var results:TextView
        fun countLabel(n:Int)=if(english)"$n songs  ›" else "$n 曲  ›"
        fun LinearLayout.option(label:String,active:Boolean,action:()->Unit)=
            chip(label,if(active)coral else plum,36){pulse=label;action()}.apply{
                if(pulse==label)pop()
                setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END
                setAutoSizeTextTypeUniformWithConfiguration(9,14,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        val genres=all.groupBy{it.group.name}.entries.sortedBy{it.value.first().group.groupOrder}
        val themes by lazy {lib.specials.sorted().map{n->n to all.count{specialMatch(n,it.query)}}}
        fun render(resetScroll:Boolean=false,changed:Boolean=false){
            if(closing)return
            if(changed){
                scrollIndex=0
                results.text=countLabel(refresh())
                results.pop()
            }
            tabs.removeAllViews();body.removeAllViews()
            if(resetScroll)(body.parent as ScrollView).scrollTo(0,0)
            listOf(ui("筛选","Filters"),ui("分类","Genres"),ui("文件夹","Folders")).forEachIndexed{i,t->
                tabs.option(t,i==tab){
                    val direction=i.compareTo(tab)
                    tab=i;render(true)
                    if(direction!=0)body.arrive(0,18*direction,0,1f)
                }
            }
            fun choose(c:String="",p:List<String> = emptyList(),t:String=""){
                category=c;folder=p;special=t;render(changed=true)
            }
            when(tab){
                0->{
                    body.caption(ui("排序","Sort by"),13,aqua)
                    sortNames.withIndex().toList().chunked(3).forEach{group->
                        val row=body.strip()
                        group.forEach{(i,name)->row.option(name,sortMode==i){sortMode=i;render(changed=true)}}
                    }
                    body.caption(ui("难度","Difficulty"),13,aqua)
                    val row=body.strip()
                    row.option(ui("全","All"),rank==null){rank=null;render(changed=true)}
                    courses.forEach{c->
                        row.chip(if(rank==c)"✓" else "●",courseColor(c),36){
                            pulse=c;rank=if(rank==c)null else c;render(changed=true)
                        }.apply{
                            contentDescription=fullCourse(c);isSelected=rank==c
                            if(pulse==c)pop()
                            if(isSelected)background=pill(courseColor(c),dp(18).toFloat()).apply{setStroke(dp(2),honey)}
                        }
                    }
                    for(group in stars.chunked(5)){
                        val line=body.strip()
                        group.forEach{n->
                            line.option("★$n",star==n){star=if(star==n)null else n;render(changed=true)}
                                .alpha=if(levels.any{it.matches(rank,n)})1f else .48f
                        }
                    }
                    body.strip().apply{
                        option(ui("仅收藏","Favorites"),favoritesOnly){favoritesOnly=!favoritesOnly;render(changed=true)}
                        option(ui("仅分支","Branches"),branchOnly){branchOnly=!branchOnly;render(changed=true)}
                    }
                }
                1->{
                    body.option(ui("全部分类","All genres")+"  ·  "+all.size,category.isEmpty() && folder.isEmpty() && special.isEmpty()){choose()}
                    for((name,entries) in genres)body.option("$name  ·  ${entries.size}",category==name){choose(c=name)}
                    for((name,count) in themes)body.option("$name  ·  $count",special==name){choose(t=name)}
                }
                else->{
                    val subset=all.filter{it.group.folders.take(browse.size)==browse}
                    if(browse.isNotEmpty())body.option(ui("‹  上一级","‹  Up"),false){browse=browse.dropLast(1);render(true);body.arrive(0,-16,0,1f)}
                    val here=browse.lastOrNull()?:ui("全部","All")
                    body.option("✓  $here  ·  ${subset.size}",folder==browse && category.isEmpty() && special.isEmpty()){choose(p=browse)}
                    val folders=subset.groupBy{it.group.folders.getOrNull(browse.size)}
                    for(name in folders.keys.filterNotNull().sorted()){
                        val items=folders.getValue(name)
                        val nested=items.any{it.group.folders.size>browse.size+1}
                        body.option("$name  ·  ${items.size}"+if(nested)"   ›" else "",folder==browse+name){
                            if(nested){browse=browse+name;render(true);body.arrive(0,16,0,1f)}else choose(p=browse+name)
                        }
                    }
                }
            }
            pulse=null
        }
        bottom.chip(ui("重置","Reset"),plum,40){
            sortMode=0;rank=null;star=null;category="";special="";folder=emptyList();browse=folder
            branchOnly=false;favoritesOnly=false;render(true,true);body.arrive(0,0,8,1f)
        }
        results=bottom.chip(countLabel(count),coral,40){close()}.apply{
            setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(9,15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        render()
        shade.alpha=0f;panel.translationX=width.toFloat()
        closeDrawer={close()}
        root.addView(overlay,FrameLayout.LayoutParams(-1,-1))
        overlay.isFocusableInTouchMode=true
        overlay.requestFocus()
        shade.animate().alpha(1f).setDuration(duration)
        panel.animate().translationX(0f).setDuration(duration).setInterpolator(android.view.animation.DecelerateInterpolator())
    }
    var free=false
        private set
    private var browsing=false
    private var selectedCourse:String?=null
    private var sheet:PracticeSheet?=null
    private var steps:StepView?=null

    private fun modesPage(){
        generation++;browsing=false
        val page=screen(true).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        menu.enter()
        val profileBar=page.strip().apply{gravity=Gravity.CENTER}
        val badge=equipped(shelf.scan(false){_,_->}.exams)
        if(badge!=null)profileBar.addView(savedPlate(badge,true),dp(112),dp(40))
        profileBar.chip(playerName+"   ›",plum,35){profileBack={modesPage()};profile()}.apply{
            layoutParams=LinearLayout.LayoutParams(dp(184),dp(35))
            setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END
        }
        val row=page.strip().apply{gravity=Gravity.CENTER}
        row.layoutParams=LinearLayout.LayoutParams(-1,0,1f)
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
        browsing=true;sheet=null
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
        val top=right.strip()
        top.chip(if(free)ui("‹  练习","‹  Practice") else ui("‹  通常","‹  Normal"),if(free)violet else coral,42){modesPage()}.apply{
            setSingleLine();setAutoSizeTextTypeUniformWithConfiguration(9,15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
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
        top.addView(searchBox,LinearLayout.LayoutParams(0,dp(42),3.2f).apply{topMargin=dp(3);marginEnd=dp(9)})
        val random=IconButton(this,"随机选曲",Color.WHITE).apply{
            background=pill(violet,dp(22).toFloat());isEnabled=false
        }
        top.addView(random,LinearLayout.LayoutParams(dp(48),dp(42)).apply{topMargin=dp(3)})
        val picker=top.chip(ui("排序/筛选","Sort/Filter"),plum,42){}.apply{
            (layoutParams as LinearLayout.LayoutParams).weight=1.65f
            setAutoSizeTextTypeUniformWithConfiguration(9,15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        picker.isEnabled=false
        picker.setSingleLine()
        // The right gutter stays clear of the grid's fast scroll thumb.
        val edge=FrameLayout(this).apply{
            contentDescription=ui("打开筛选","Open filters")
            setOnClickListener{if(picker.isEnabled)picker.performClick()}
            var startX=0f
            var startY=0f
            setOnTouchListener{v,e->
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN->{startX=e.rawX;startY=e.rawY}
                    MotionEvent.ACTION_UP->{
                        val dx=startX-e.rawX
                        val dy=kotlin.math.abs(startY-e.rawY)
                        if(dx>dy || (kotlin.math.abs(dx)<dp(8) && dy<dp(8)))v.performClick()
                    }
                }
                true
            }
        }
        (row.parent as FrameLayout).addView(edge,FrameLayout.LayoutParams(dp(29),dp(150),Gravity.RIGHT or Gravity.CENTER_VERTICAL))
        top.icon("设置",Color.WHITE){menu.stop();generation++;settings()}
        top.arrive(30,0,-14)
        val status=right.caption(ui("正在读取曲库…","Loading library…"),13)
        status.setSingleLine();status.ellipsize=android.text.TextUtils.TruncateAt.END
        val songs=GridView(this).apply{
            isFastScrollEnabled=false
            isVerticalScrollBarEnabled=false
            numColumns=if(wideGrid)3 else 2;horizontalSpacing=dp(6);verticalSpacing=dp(5)
            selector=android.graphics.drawable.ColorDrawable(0)
        }
        val catalog=right.strip().apply{
            layoutParams=LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=dp(7)}
        }
        val empty=catalog.caption(ui("暂无匹配歌曲","No matches"),16).apply{
            layoutParams=LinearLayout.LayoutParams(0,-1,1f)
            visibility=View.GONE
        }
        catalog.addView(songs,LinearLayout.LayoutParams(0,-1,1f))
        catalog.addView(SongScrollRail(songs),dp(24),-1)
        catalog.arrive(80,28,0)
        var all=listOf<Entry>()
        var filtered=all
        var errors=listOf<String>()
        var previewId=0
        var initialized=false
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
                    left.strip().chip(ui("设置","Settings"),coral){settings()}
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
                tag="fav"
                isSoundEffectsEnabled=false
                setOnClickListener{
                    click();setOpt("fav."+e.file.path,if(favorite(e))0 else 1)
                    updateStar();if(favoritesOnly)refreshList() else adapter.notifyDataSetChanged()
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
                val speed=(if(uniform)iconLabel("同速")+" " else "")+"%.2f×".format(opt("speed",100)/100.0)
                val options=listOfNotNull(speed,if(small)ui("小","Small") else null,modes[mode].takeIf{mode!=0},
                    if(auto)"AUTO" else null,if(opt("mod.roll")==1)ui("自动连打","Auto roll") else null,
                    if(rateIndex!=0)"${rates[rateIndex]}%" else null,
                    if(opt(TimingWindows.KEY)==1)iconLabel("严判") else null,
                    opt(LifeChallenge.OK_KEY).takeIf{it>0}?.let{ui("可","OK")+" $it"},
                    opt(LifeChallenge.MISS_KEY).takeIf{it>0}?.let{ui("不可","Miss")+" $it"})
                flags.text=options.joinToString("  ·  ")
                controls.removeAllViews()
                lateinit var modButton:TextView
                modButton=controls.chip("MOD",if(options.size>1 || uniform || opt("speed",100)!=100)violet else plum,44){
                    mods(modButton){refresh()}
                }
                val play=controls.chip(if(free)ui("谱面选段","Select bars") else ui("▶  开始","▶  Play"),coral,44){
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
                        for(chart in charts){
                            val d=chart.difficulty()
                            val medal=medal(e,d)
                            levels.chip("$d"+if(medal.isEmpty())"" else "\n$medal",courseColor(d.course),46){
                                prefs.edit().putString("last."+e.file.path,key(chart)).apply()
                                pick(chart);levels.getChildAt(charts.indexOf(chart))?.pop()
                            }.apply{
                                tag=chart;textSize=sp(if(medal.isEmpty())15 else 13)
                                contentDescription=courseLabel(d.course)+text.toString()
                                arrive((levels.childCount-1)*24L,0,10,.88f)
                            }
                        }
                        pick(charts.firstOrNull{key(it)==last}?:charts.first())
                        if(listen && hasWindowFocus() && game==null)menu.demo(pair.second,pair.first.demoMs)
                    }
                }
            },45)
        }
        fun filter(){
            val labels=listOfNotNull(sortNames[sortMode],categoryTitle(),rank?.let{fullCourse(it)},star?.let{"★$it"},
                if(favoritesOnly)ui("收藏","Favorites") else null,if(branchOnly)ui("分支","Branches") else null)
            picker.background=pill(if(labels.size>2 || category.isNotEmpty() || folder.isNotEmpty() ||
                special.isNotEmpty() || sortMode!=0)violet else plum,dp(24).toFloat())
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
            // Filtering must not replace the current song, its chart or its preview.
            if(!initialized && all.isNotEmpty()){
                initialized=true
                select(all.find{it.file.path==remembered}?:filtered.firstOrNull()?:all.first(),false)
            }
            random.isEnabled=filtered.isNotEmpty()
            random.alpha=if(random.isEnabled)1f else .4f
            adapter.notifyDataSetChanged()
            val count=if(english)"Songs   ${filtered.size} / ${all.size}" else "曲库   ${filtered.size} / ${all.size}"
            val warning=if(errors.isEmpty())"" else if(english)"    ${errors.size} errors · Details" else "    ${errors.size} 个错误 · 查看"
            status.text=count+warning+"   ·   "+labels.joinToString(" · ")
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
        status.setOnClickListener{if(errors.isNotEmpty())AlertDialog.Builder(this).setTitle((if(english)"Scan errors · ${errors.size}" else "扫描异常 · ${errors.size}")).setItems(errors.toTypedArray()){_,i->AlertDialog.Builder(this).setMessage(errors[i]).show()}.show()}
        songs.setOnItemClickListener{_,_,i,_->
            click()
            field.clearFocus()
            getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken,0)
            select(filtered[i],true);adapter.notifyDataSetChanged()
        }
        songs.setOnItemLongClickListener{_,_,i,_->
            val e=filtered[i]
            if(entry?.file==e.file)left.findViewWithTag<View>("fav")?.performClick()
            else {setOpt("fav."+e.file.path,if(favorite(e))0 else 1);filter()}
            true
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
                songs.emptyView=empty
                picker.isEnabled=true
                picker.setOnClickListener{
                    click();field.clearFocus()
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(field.windowToken,0)
                    libraryDrawer(row.parent as FrameLayout,result,filtered.size){
                        filter();songs.setSelection(0)
                        if(motion()){
                            val target=if(filtered.isEmpty())empty else songs
                            target.animate().cancel()
                            target.alpha=.6f;target.translationY=dp(8).toFloat()
                            target.animate().alpha(1f).translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                                .setStartDelay(0).setDuration(165).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
                        }
                        filtered.size
                    }
                }
                if(all.isEmpty())select(null,false)
                filter();songs.setSelection(scrollIndex.coerceAtMost((filtered.size-1).coerceAtLeast(0)))
            }}
        }
    }
    private var calibration:Calibration?=null
    private fun calibrate(){
        menu.stop()
        val row=screen()
        val tools=row.panel(.20f)
        tools.gravity=Gravity.CENTER
        tools.caption(ui("自动校准","Calibration"),20)
        tools.chip(ui("‹  设置","‹  Settings"),plum){settings()}
        val panel=row.panel(.60f)
        val actions=row.panel(.20f).apply{gravity=Gravity.CENTER}
        actions.chip(ui("重测","Retry"),violet){calibrate()}
        lateinit var meter:Calibration
        val apply=actions.chip(ui("应用","Apply"),coral){
            if(meter.stable){
                prefs.edit().putInt("judge",meter.judgement).apply()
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
    private var inAbout=false
    private fun about(){
        inAbout=true
        val url="https://github.com/dong628/Taiko-Pulse"
        val version=packageManager.getPackageInfo(packageName,0).versionName.orEmpty()
        val row=screen()
        val brand=row.panel(.44f).apply{
            gravity=Gravity.CENTER
            setPadding(dp(14),dp(14),dp(14),dp(14))
        }
        brand.addView(ImageView(this).apply{
            setImageResource(R.drawable.festival_logo)
            scaleType=ImageView.ScaleType.FIT_CENTER
            contentDescription="Taiko Pulse"
        },-1,dp(104))
        brand.caption(ui("版本  ","Version  ")+version,17)
        brand.arrive(dx=-18,dy=0)
        val info=row.panel(.56f).apply{
            gravity=Gravity.CENTER
            background=surface(0xff403674.toInt(),0xff191536.toInt(),dp(22).toFloat())
            setPadding(dp(16),dp(8),dp(16),dp(8))
        }
        info.caption(ui("关于 Taiko Pulse","About Taiko Pulse"),21)
        info.caption("GitHub",14,aqua).apply{gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL;height=dp(38)}
        info.chip(url,teal,44){
            try{
                startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)))
            }catch(_:android.content.ActivityNotFoundException){
                toast(ui("未找到浏览器","No browser available"))
            }
        }.apply{
            setSingleLine()
            setAutoSizeTextTypeUniformWithConfiguration(8,15,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        info.addView(View(this),-1,dp(20))
        info.chip(ui("重置所有设置","Reset all settings"),coral,40){
            AlertDialog.Builder(this@MainActivity)
                .setTitle(ui("重置所有设置？","Reset all settings?"))
                .setMessage(ui("语言、音量、校准、鼓面、MOD 和筛选等设置将恢复默认值。曲库、收藏、成绩和个人档案会保留。",
                    "Restore defaults for language, audio, calibration, pads, mods and filters. Your songs, favorites, records and profile will be kept."))
                .setNegativeButton(ui("取消","Cancel"),null)
                .setPositiveButton(ui("重置","Reset")){_,_->resetSettings()}
                .show()
        }
        info.chip(ui("‹  返回设置","‹  Settings"),plum,40){settings()}
        info.arrive(dx=18,dy=0)
    }
    private fun resetSettings(){
        // Settings share storage with scores, earned badges, favorites and the profile.
        val edit=prefs.edit()
        for(key in listOf("english","fps","flight","clicks","demo","motion","drumVolume","musicVolume",
            "lead","offset","judge","visual","layout","ratio","singleRatio","classic","speed",
            "mod.small","mod.auto","mod.roll","mod.mode","mod.rate","mod.uniform","mod.bpm",TimingWindows.KEY,LifeAction.KEY,LifeChallenge.OK_KEY,LifeChallenge.MISS_KEY,"practice.spacing")){
            edit.remove(key)
        }
        for(layout in 0..2)for(i in 0..1){
            edit.remove("pad$layout.x$i").remove("pad$layout.y$i")
        }
        edit.apply()
        english=false
        mode=0;rateIndex=0;auto=false;small=false
        sortMode=0;rank=null;star=null;category="";folder=emptyList();special=""
        branchOnly=false;favoritesOnly=false;search="";scrollIndex=0;selectedCourse=null
        settings()
        toast(ui("设置已重置","Settings reset"))
    }
    private var editingPads=false
    fun settings(){
        inAbout=false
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
            chip(ui("个人档案 · 统计","Profile · Stats"),teal,button(35)){profileBack={settings()};profile()}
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
            strip().apply{
                chip(ui("导入歌曲","Import songs"),surface,button(35)){launchPicker()}
                chip(ui("关于","About"),teal,button(35)){about()}
            }
            slider(ui("鼓声音量","Drums"),"drumVolume",0,200,100,"%")
            slider(ui("音乐音量","Music"),"musicVolume",0,100,65,"%")
            val single=opt("layout")==1
            slider(ui("咚区域比例","Center size"),if(single)"singleRatio" else "ratio",25,if(single)135 else 90,opt("ratio",62),"%")
            strip().apply{
                val layouts=listOf(ui("双鼓","Dual"),ui("单鼓","Single"),ui("四分区","4 zones"))
                chip(layouts[opt("layout")],surface,button(39)){}.apply{
                    setOnClickListener{
                        click();setOpt("layout",(opt("layout")+1)%layouts.size)
                        settings()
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
    val rates=listOf(100,75,50,85,90,110,125,150)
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
            if(active?.branches!=null)"  ·  N" else "",16)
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
            val sequence=if(opt("mod.uniform")==1)notes.map{it.copy(speed=plan.chart.scrollSpeed(it,true))} else notes
            steps=StepView(this,HandSequence(sequence))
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
        val usedRate=game?.usedRate==true
        stopGame()
        exam?.let{examResult(it,r);return}
        val chart=active!!
        val record=key(chart)
        val ranked=!r.endedEarly && !usedRate && !free && loop==null && !auto && rateIndex==0 && mode==0 && !small && opt("mod.roll")==0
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
                songReport(r,ranked,improved,oldBest)
            }
        }else songReport(r,ranked,improved,oldBest)
    }
    private fun songReport(r:Results,ranked:Boolean,improved:Boolean,oldBest:Int){
        val record=key(active!!)
        val chart=active!!
        val heading=when{
            r.endedEarly->ui("血量耗尽 · 不计纪录","Out of HP · Unranked")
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
        if(!r.endedEarly && !english && r.soul>=r.clearAt && r.good+r.ok>0){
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
        nav.chip(ui("↻    再来一次","↻    Retry"),coral,42){restart()}
        val burst=if(!r.endedEarly && r.good+r.ok>0 && (improved || r.miss==0 || r.soul>=r.clearAt)){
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
            closeDrawer!=null->closeDrawer?.invoke()
            profileBack!=null->closeProfile()
            inAbout || calibration!=null || editingPads->settings()
            steps!=null->quit()
            game!=null->game?.requestPause()
            interlude!=null->return
            exam!=null->danPage()
            inSettings || active!=null->home()
            browsing->modesPage()
            else->super.onBackPressed()
        }
    }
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
