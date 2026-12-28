package dev.taiko.app

import android.graphics.*
import android.os.SystemClock
import android.view.*
import kotlin.math.*

class Stage(private val host:MainActivity,private val source:Chart,private val player:StageAudio,
            private val auto:Boolean,private var rate:Double,private val loop:LongRange?):View(host){
    private val rainbow=IntArray(50){Color.HSVToColor(floatArrayOf(it*7.2f,.75f,.96f))}
    private val route=Route(source.branches,1.0)
    private val scoring=Arcade(source)
    private val arcade=host.examGauge?:scoring
    private val conditions=host.examBars()
    // Keep every note, branch and scoring cursor in source milliseconds.
    // Only wall-clock durations and real-time judgement windows scale with playback.
    var usedRate=rate!=1.0
        private set
    private var pendingRate=rate
    private var resumePoint=Double.NEGATIVE_INFINITY
    private var replayPending=false
    private var frozen=0.0
    private var originMs=0.0
    private var leadIn=850L
    private val showStats=host.opt("fps",1)==1
    private val pads=Pads(host)
    private val begin=(loop?.first?:0).toDouble()
    private val limit=(loop?.last?:0).toDouble()
    private var entryTime=begin
    private val laneSpeed get()=if(uniform)speed/rate else speed.toDouble()
    private var round=1
    private var seeking=false
    private val uniform=host.examGauge==null && host.opt("mod.uniform")==1
    // In uniform mode the slider is expressed in BPM. Normalize the chart once.
    private val chart=source.copy(notes=(source.notes+source.branches?.other.orEmpty()).sortedBy{it.time}.mapNotNull{
        if(loop!=null && (it.end<loop.first || (it.type>=5 && it.end==loop.first.toDouble()) || it.time>=loop.last))null
        else it.copy(time=if(loop==null)it.time else max(begin,it.time),
            end=if(loop==null)it.end else min(limit,it.end),speed=if(uniform)1.0/240000 else it.speed)
    })
    private val histogram=IntArray(21)
    private val effects=if(host.motion())StageEffects() else null
    private val flight=host.opt("flight",1)==1
    private val launches=LongArray(20)
    private val types=IntArray(20)
    private var next=0
    private var early=0
    private var late=0
    private var sum=0.0
    private var contact=0L
    private var contactRed=false
    private var lastGood=0L
    private var lastColor=0
    private var cueTime=0L
    private var cueRed=false

    private val sound=Drums(host)
    private val lead=host.opt("lead",25)
    private val offset=host.opt("offset")
    private val assist=host.examGauge==null && host.opt("mod.roll")==1
    private val rollPlan=if(auto || assist)chart.notes.filter{it.type>=5}.flatMap{n->
        if(assist)n.rollTimes(source.difficulty().course,1.0).map{it to n}
        else List(ceil((n.end-n.time)/70).toInt().coerceIn(0,
            if(n.target>0)n.target.coerceAtMost(10000) else 10000)){(n.time+it*70) to n}
    }.sortedBy{it.first} else emptyList()
    private val autoSounds=if(auto)(rollPlan+chart.notes.filter{it.type in 1..4}.map{it.time to it})
        .sortedBy{it.first} else rollPlan
    private var rollCursor=0
    private var cue=0
    private val audioTick=object:Runnable {
        override fun run(){
            if(dead || paused || seeking || cue>=autoSounds.size)return
            val position=clock(SystemClock.uptimeMillis())
            if(loop!=null && position<entryTime){
                postDelayed(this,((entryTime-position)/rate).toLong().coerceIn(1,80))
                return
            }
            val t=position+(lead-offset)*rate
            while(cue<autoSounds.size && autoSounds[cue].first<=t){
                val n=autoSounds[cue++].second
                if(!route.active(n))continue
                cueRed=n.type>=5 || n.type%2==1
                sound.play(cueRed);cueTime=SystemClock.uptimeMillis()
                effects?.contact(drumX(if(cue%2==0)w*.25f else w*.75f),h*(if(cueRed).82f else .50f),cueRed,cueTime)
            }
            if(cue<autoSounds.size)postDelayed(this,((autoSounds[cue].first-t)/rate).toLong().coerceIn(1,80))
        }
    }
    private var fpsStart=0L
    private var frames=0
    private var stats="— FPS"
    private var lastFrame=0L
    private var longest=0L
    private val synced=PlaybackClock()
    private var firstVisible=0
    private val layout=pads.layout

    private val judge=host.opt("judge")
    private val visual=host.opt("visual")
    private var speed=if(uniform)host.opt("mod.bpm",180).toFloat() else host.opt("speed",100)/100f
    private val events=chart.notes.filter{it.type!=-1}
    private val bars=chart.notes.filter{it.type==-1}
    private val hits=events.filter{it.type in 1..4}
    private val rolls=events.filter{it.type>=5}
    private val finish=max((events.maxOfOrNull{it.end}?:0.0)+800,player.duration.toDouble())
    private var index=0
    private var combo=0
    private var best=0
    private var good=0
    private var ok=0
    private var miss=0
    private var bonus=0
    private var score=0
    private var missed=false
    private var flash=0L
    private var fx=0f
    private var fy=0f
    private var paused=false
    private var dead=false
    private var started=false
    private var ended=0L
    private var base=SystemClock.uptimeMillis()+max(1500L,1500L-((chart.notes.firstOrNull()?.time?:0.0)/rate).toLong())
    private var pauseAt=0L
    private var lastRoll:Note?=null
    private var taps=0
    private val performance=Performance(maxOf(player.duration.toDouble(),events.maxOfOrNull{it.end}?:0.0,1.0))
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private val red=0xffff4465.toInt()
    private val blue=0xff13bad2.toInt()
    private val dark=0xff2b2251.toInt()
    private val cream=0xfffff6ff.toInt()
    private val gold=0xffffc14a.toInt()
    private val w get()=width.toFloat()
    private val h get()=height.toFloat()


    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        val screen=display ?: return
        val target=screen.supportedModes.filter{
            it.physicalWidth==screen.mode.physicalWidth && it.physicalHeight==screen.mode.physicalHeight
        }.maxByOrNull{it.refreshRate} ?: return
        host.window.attributes=host.window.attributes.apply{
            preferredDisplayModeId=target.modeId
            preferredRefreshRate=target.refreshRate
        }
        if(loop!=null)rewind() else if(auto || assist)post(audioTick)
    }
    override fun onDetachedFromWindow(){
        host.window.attributes=host.window.attributes.apply{
            preferredDisplayModeId=0;preferredRefreshRate=0f
        }
        super.onDetachedFromWindow()
    }
    private fun fps(now:Long){
        if(fpsStart==0L){fpsStart=now;lastFrame=now;return}
        longest=max(longest,now-lastFrame)
        lastFrame=now
        frames++
        if(now-fpsStart>=1000){
            stats="${(frames*1000.0/(now-fpsStart)).roundToInt()} FPS · ${display?.refreshRate?.roundToInt()} Hz"
            android.util.Log.i("TaikoFrame","$stats maxGap=${longest}ms")
            fpsStart=now;frames=0;longest=0
        }
    }
    private fun rewind(){
        resumePoint=Double.NEGATIVE_INFINITY;replayPending=false
        val pre=PracticeLead(begin,rate,chart.notes,laneSpeed,offset+visual)
        entryTime=pre.entry
        originMs=pre.origin
        leadIn=pre.silence
        removeCallbacks(audioTick)
        seeking=true
        if(started && ended==0L)player.pause()
        started=false;ended=0
        cue=0;firstVisible=0;index=0;rollCursor=0;performance.clear();lastRoll=null;taps=0
        route.reset();histogram.fill(0);launches.fill(0);arcade.reset();score=0;combo=0;best=0;good=0;ok=0;miss=0;bonus=0;early=0;late=0;sum=0.0
        missed=false;flash=0;lastGood=0;cueTime=0;contact=0;launches.fill(0)
        player.seekTo(originMs.roundToLong())
    }
    init{
        player.onSeek={
            seeking=false
            base=(if(paused)pauseAt else SystemClock.uptimeMillis())+leadIn
            if(paused)frozen=originMs-leadIn*rate
            if((auto || assist) && !paused)post(audioTick)
            android.util.Log.i("TaikoLoop","round=$round position=$originMs entry=$entryTime begin=$begin rate=$rate")
            invalidate()
        }
        player.onEnd={if(!seeking)ended=SystemClock.uptimeMillis()}
        val gain=host.opt("musicVolume",65)/100f
        player.setVolume(gain)
        player.onError={
            host.quit()
            android.widget.Toast.makeText(host,ui("音频播放失败","Playback failed"),1).show()
        }
        player.sample={stamp,ms->
            if(!paused && started && !seeking && ended==0L && ms>0){
                val now=SystemClock.uptimeMillis()
                synced.sync(now,ms/rate+(now-stamp))
            }
        }
    }
    private fun clock(now:Long):Double=when{
        paused->frozen
        ended!=0L->player.duration+(now-ended)*rate
        seeking->originMs-leadIn*rate
        !started->originMs+(now-base)*rate
        else->synced.at(now)*rate
    }
    // Keep the actual randomized notes and resolved branches for result practice.
    fun playedChart():Chart{
        val branches=source.branches?:return source
        val played=(source.notes+branches.other).filter{route.active(it)}.sortedBy{it.time}
        return source.copy(notes=played,branches=null)
    }
    fun close(){
        dead=true;removeCallbacks(audioTick);player.release();sound.release()
    }
    fun pause(){
        if(dead||paused)return
        sound.pause();removeCallbacks(audioTick)
        pauseAt=SystemClock.uptimeMillis();frozen=clock(pauseAt);paused=true
        if(started && ended==0L)player.pause()
        invalidate()
    }
    private fun resume(){
        fpsStart=0L;frames=0;longest=0
        sound.resume();paused=false
        rate=pendingRate
        usedRate=usedRate || rate!=1.0
        if(loop!=null && frozen<begin && !resumePoint.isFinite() && !seeking){
            rewind()
        }else if(!seeking && (started || resumePoint.isFinite()) && ended==0L){
            // Keep all scoring cursors and branch choices at the original pause.
            resumePoint=max(resumePoint,frozen)
            originMs=max(0.0,resumePoint-2000*rate)
            replayPending=true
            android.util.Log.i("TaikoResume","from=$originMs to=$resumePoint score=$score combo=$combo miss=$miss bonus=$bonus")
            leadIn=(2000+(originMs-resumePoint)/rate).roundToLong().coerceAtLeast(0)
            firstVisible=0;started=false;seeking=true
            flash=0;lastGood=0;cueTime=0;contact=0;launches.fill(0)
            player.seekTo(originMs.roundToLong())
        }else{
            val now=SystemClock.uptimeMillis()
            if(!started && !seeking)base=now+((originMs-frozen)/rate).roundToLong()
            if(ended!=0L)ended=now-((frozen-player.duration)/rate).roundToLong()
            if((auto || assist) && !seeking)post(audioTick)
        }
        invalidate()
    }
    private fun hit(n:Note,delta:Double){
        if(!auto)histogram[(delta/10).roundToInt().coerceIn(-10,10)+10]++
        if(flight){
            launches[next]=SystemClock.uptimeMillis()
            types[next]=n.type
            next=(next+1)%launches.size
        }
        sum+=delta
        if(delta<0)early++ else if(delta>0)late++
        lastGood=SystemClock.uptimeMillis()
        val perfect=abs(delta)<=35
        lastColor=if(perfect)gold else 0xff6defff.toInt()
        index++
        missed=false
        performance.mark(n.time,if(perfect)0 else 1)
        if(perfect)good++ else ok++
        route.judge(if(perfect)2 else 1);if(arcade!==scoring)arcade.hit(perfect)
        score+=scoring.hit(perfect)
        best=max(best,++combo)
        effects?.combo(combo)
        flash=SystemClock.uptimeMillis()
    }
    private fun advance(t:Double){
        route.update(t)
        while(index<hits.size){
            val n=hits[index]
            if(!route.active(n) && n.time-t<=100*rate){index++;continue}
            if(auto && n.time<=t){
                hit(n,0.0)
            }else if(t-n.time>100*rate){
                performance.mark(n.time,2)
                route.judge(0);arcade.miss();lastGood=0;index++;miss++;combo=0;missed=true;flash=SystemClock.uptimeMillis()
            }else break
        }
    }

    private fun roll(n:Note,inner:Boolean){
        if(n!==lastRoll){lastRoll=n;taps=0}
        if(n.target>0 && (!inner||taps>=n.target))return
        route.roll();taps++;bonus++;score+=100
        missed=false
    }
    private fun drumX(x:Float)=if(layout==1)w*.5f else if(x<w/2)w*.25f else w*.75f
    private val durationMs=player.duration.toLong().coerceAtLeast(1)
    private fun mmss(seconds:Long)="${seconds/60}:"+ (seconds%60).toString().padStart(2,'0')
    private val totalTime=mmss(durationMs/1000)
    private var shownSecond=-1L
    private var timeLabel=""
    private var a=loop?.first?:0L
    private var b=loop?.last?:durationMs
    private var drag=-1
    private var origin=0L
    private var music=host.opt("musicVolume",65)
    private fun at(x:Float)=(((x/w-.1f)/.8f).coerceIn(0f,1f)*durationMs).roundToLong()
    private fun stamp(ms:Long)="%d:%02d.%d".format(ms/60000,ms/1000%60,ms/100%10)
    private fun pausedTouch(e:MotionEvent){
        val x=e.x/w
        val y=e.y/h
        val point=at(e.x)
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            drag=-1
            when{
                y in .216f.. .39f && durationMs>=1000 && !host.free && host.examGauge==null -> {
                    origin=point
                    val threshold=durationMs*.035
                    drag=when{
                        abs(point-a)<threshold && abs(point-a)<=abs(point-b)->3
                        abs(point-b)<threshold->4
                        else->5
                    }
                }
                y in .42f.. .65f && x in .075f.. .925f ->drag=when{
                    x<.36f->0
                    x<.64f->1
                    else->if(host.examGauge==null)2 else -1
                }
                y in .72f.. .91f ->{
                    host.click()
                    when(x){
                        in .075f.. .265f->if(host.free)host.leavePractice() else host.quit()
                        in .295f.. .485f->host.restart()
                        in .515f.. .705f->if(host.free)host.quit() else if(loop!=null && a==loop.first && b==loop.last)host.practice(0,0)
                            else if(a!=0L || b!=durationMs)host.practice(a,b)
                        in .735f.. .925f->resume()
                    }
                    return
                }
            }
        }
        if(e.actionMasked==MotionEvent.ACTION_CANCEL){
            if(drag==2)pendingRate=host.rates[host.opt("mod.rate")]/100.0
            drag=-1;invalidate();return
        }
        if(drag<0 || e.actionMasked !in 0..2)return
        if(drag in 0..2){
            val fraction=((x-(.1f+.28f*drag))/.24f).coerceIn(0f,1f)
            when(drag){
                0->speed=if(uniform)(30+570*fraction).roundToInt().toFloat() else (5+75*fraction).roundToInt()/20f
                1->{music=(100*fraction).roundToInt();player.setVolume(music/100f)}
                2->pendingRate=host.rates.minBy{abs(it-(50+100*fraction))}/100.0
            }
        }else when(drag){
            3->a=min(point,b-1000)
            4->b=max(point,a+1000)
            5->{
                a=min(point,origin).coerceAtMost(durationMs-1000)
                b=max(max(point,origin),a+1000)
            }
        }
        if(e.actionMasked==MotionEvent.ACTION_UP){
            when(drag){
                0->if(uniform)host.setOpt("mod.bpm",speed.toInt()) else host.setOpt("speed",(speed*100).roundToInt())
                1->host.setOpt("musicVolume",music)
                2->host.setRate((pendingRate*100).roundToInt())
            }
            drag=-1
        }
        invalidate()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(dead)return true
        if(paused){pausedTouch(e);return true}
        if(e.actionMasked !in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN))return true
        val x=e.getX(e.actionIndex);val y=e.getY(e.actionIndex)
        if(y<h*.19f && x>w*.8f){host.click();pause();return true}
        if(auto)return true
        val inner=pads.red(x,y,w,h)
        fx=x;fy=y;sound.play(inner);contact=SystemClock.uptimeMillis();contactRed=inner
        effects?.contact(x,y,inner,contact)
        val now=SystemClock.uptimeMillis()
        val eventClock=clock(now)-(now-e.eventTime)*rate
        if(seeking || eventClock<resumePoint || (loop!=null && eventClock<entryTime))return true
        val t=eventClock-(judge+offset)*rate
        advance(t)
        val n=hits.getOrNull(index)
        if(n!=null && abs(t-n.time)<=100*rate && inner==(n.type%2==1))hit(n,(t-n.time)/rate)
        else if(!assist)rolls.firstOrNull{route.active(it) && t>=it.time && t<it.end}?.let{roll(it,inner)}
        return true
    }
    override fun onDraw(c:Canvas){
        if(dead)return
        val now=if(paused)pauseAt else SystemClock.uptimeMillis()
        if(!paused && !seeking && !started && now>=base){
            started=true
            synced.reset(now,originMs/rate+(now-base))
            player.start(rate,fadeIn=loop!=null && !replayPending)
        }
        if(!paused)fps(now)
        val playhead=clock(now)
        val replay=playhead<resumePoint
        val counting=loop!=null && !replay && playhead<entryTime
        if(!replay && replayPending && !paused && !seeking){
            replayPending=false
            android.util.Log.i("TaikoResume","at=$playhead score=$score combo=$combo miss=$miss bonus=$bonus")
        }
        val time=playhead-offset*rate
        if(loop!=null && !paused && !seeking && (playhead>=limit || ended!=0L)){
            round++;rewind();invalidate();return
        }
        val t=if(auto)time else time-judge*rate
        if(!paused && !seeking && !replay && !counting){
            advance(t)
            while(rollCursor<rollPlan.size && rollPlan[rollCursor].first<=time){
                val note=rollPlan[rollCursor++].second
                if(route.active(note))roll(note,true)
            }
            if(loop==null && t>=finish && ended!=0L){
                post{if(!dead)host.result(Results(score,good,ok,miss,best,bonus,early,late,sum,arcade.percent,arcade.clearAt,histogram.copyOf()).also{it.sections=performance})}
                return
            }
        }
        fun text(s:String,x:Float,y:Float,size:Float,color:Int){
            ink.color=color;ink.textSize=min(h,w*.49f)*size;c.drawText(s,x,y,ink)
        }
        fun dot(x:Float,y:Float,r:Float,color:Int){ink.color=color;c.drawCircle(x,y,r,ink)}
        fun box(x:Float,y:Float,right:Float,bottom:Float,color:Int){
            ink.color=color;c.drawRect(x,y,right,bottom,ink)
        }
        c.drawColor(cream)
        val pulse=(1-(now-lastGood)/170f).coerceIn(0f,1f)
        val progress=(if(loop==null)time/finish else (time-begin)/(limit-begin)).toFloat().coerceIn(0f,1f)
        box(0f,h*.42f,w,h*.44f,0xffddd5c9.toInt())
        box(0f,h*.42f,w*progress,h*.44f,red)
        val second=playhead.toLong().coerceIn(0,durationMs)/1000
        if(second!=shownSecond){
            shownSecond=second
            timeLabel="${mmss(second)}  /  $totalTime"
        }
        text(timeLabel,w*.15f,h*.049f,.039f,violet)
        text(if(loop==null)"$score" else (if(english)"#$round   ·   $score" else "循环 $round   ·   $score"),w*.15f,h*.135f,if(loop==null).075f else .049f,dark)
        text((if(english)"$combo Combo" else "$combo 连击"),w*.36f,h*.105f,.055f+.009f*pulse,red)
        text(if(auto)"AUTO   Ⅱ" else if(assist)ui("连打  Ⅱ","Roll  Ⅱ") else ui("暂停  Ⅱ","Pause  Ⅱ"),w*.918f,h*.102f,.048f,dark)
        val cell=w*.0067f
        val left=w*.455f
        for(i in 0 until 50){
            val x=left+cell*i
            val filled=arcade.percent>=(i+1)*2
            val color=when{
                !filled->0xffdcd5e7.toInt()
                arcade.percent==100->rainbow[(i+(now/45%50).toInt())%50]
                i*2>=arcade.clearAt->gold
                else->red
            }
            box(x,h*.04f,x+cell*.86f,h*.077f,color)
        }
        val mark=left+cell*arcade.clearAt/2
        box(mark-2,h*.024f,mark+2,h*.088f,dark)
        text((if(english)"Soul ${arcade.percent}%" else "魂 ${arcade.percent}%"),w*.505f,h*.133f,.039f,if(arcade.cleared)coral else dark)
        text(if(showStats)stats else if(conditions!=null)conditions.position else if(arcade.cleared)ui("通关","Clear") else (if(english)"Goal ${arcade.clearAt}%" else "目标 ${arcade.clearAt}%"),w*.69f,h*.132f,.035f,dark)
        val y=h*.29f
        val line=w*PracticeLead.LINE.toFloat()
        val r=min(h*.067f,w*.032f)
        box(0f,h*.16f,w,h*.42f,dark)
        val viewTime=time-visual*rate
        val laneSpeed=this.laneSpeed
        val half=max(1.5f,h*.0018f)
        if(!counting)for(n in bars){
            if(!route.active(n))continue
            val x=line+((n.time-viewTime)*n.speed*w*laneSpeed).toFloat()
            if(x<line-r*1.35f || x>w+half)continue
            box(x-half,h*.16f,x+half,h*.42f,0x90e9e4ff.toInt())
        }
        dot(line,y,r*1.35f,cream);dot(line,y,r*1.23f,dark)
        if(!counting)while(firstVisible<events.size && events[firstVisible].end<viewTime-200)firstVisible++
        c.save()
        c.clipRect(w*.112f,h*.16f,w,h*.42f)
        if(!counting)for(i in events.lastIndex downTo firstVisible){
            val n=events[i]
            if(!route.active(n) || n.end<viewTime-200)continue
            val x=line+((n.time-viewTime)*n.speed*w*laneSpeed).toFloat()
            val end=line+((n.end-viewTime)*n.speed*w*laneSpeed).toFloat()
            if(min(x,end)>w+r*2 || max(x,end)<-r*2)continue
            if(n.type in 1..4 && (!replay || n.time<viewTime) && n.time<(hits.getOrNull(index)?.time?:Double.MAX_VALUE))continue
            val size=if(n.type in 3..4 || n.type==6)r*1.42f else r
            val ghost=replay && n.time<resumePoint-(offset+if(auto)0 else judge)*rate
            val color=if(ghost)0xff877ca8.toInt() else when(n.type){1,3->red;2,4->blue;else->gold}
            if(n.type>=5){
                if(n.target>0 && lastRoll===n && taps>=n.target)continue
                box(min(x,end),y-r*.62f,max(x,end),y+r*.62f,gold);dot(end,y,r*.62f,gold)
            }
            val head=if(n.type>=5 && viewTime in n.time..n.end)line else x
            dot(head,y,size,if(n.fever)gold else cream);dot(head,y,size*.86f,color)
            dot(head,y,size*.28f,dark)
        }
        c.restore()
        pads.draw(c,w,h)
        val tapAge=(now-(if(auto)cueTime else contact))/180f
        if(effects==null && tapAge in 0f..1f){
            val center=if(auto)drumX(w*.25f) else fx
            val down=if(auto)cueRed else contactRed
            val top=if(auto)h*(if(down).82f else .50f) else fy
            ink.style=Paint.Style.STROKE;ink.strokeWidth=r*.12f
            dot(center,top,r*(.7f+tapAge*1.4f),((200*(1-tapAge)).toInt() shl 24) or 0xffffff)
            ink.style=Paint.Style.FILL
        }
        if(pulse>0){
            c.save();c.clipRect(w*.112f,h*.16f,w,h*.42f)
            val perfect=lastColor==gold
            val count=if(perfect)12 else 6
            ink.style=Paint.Style.STROKE
            ink.strokeWidth=r*(.07f+.12f*pulse)
            val tint=(lastColor and 0xffffff) or ((pulse*255).toInt() shl 24)
            dot(line,y,r*(1.9f-.9f*pulse),tint)
            if(perfect)dot(line,y,r*(1.3f-.8f*pulse),tint)
            ink.style=Paint.Style.FILL
            for(i in 0 until count){
                val angle=i*2*PI/count
                val dist=r*(1.25f+(if(perfect)1.1f else .65f)*(1-pulse))
                val px=line+cos(angle).toFloat()*dist
                val py=y+sin(angle).toFloat()*dist
                val size=r*.18f*pulse
                if(perfect){
                    c.save();c.rotate(45f,px,py);box(px-size,py-size,px+size,py+size,tint);c.restore()
                }else dot(px,py,size,tint)
            }
            c.restore()
        }
        // A fixed readout to the left of the lane, away from judgement effects.
        val activeRoll=if(counting)null else rolls.firstOrNull{route.active(it) && t>=it.time && t<it.end}
        val recent=lastRoll?.takeIf{t>=it.end && t-it.end<240}
        val counter=activeRoll?:recent
        if(chart.branches!=null && counter==null && !missed)text(when(route.path){0->"N";1->"E";else->"M"},w*.055f,y+h*.022f,.06f,gold)
        val cross=missed && now-flash<240
        if(counter!=null || cross){
            val cx=w*.059f
            ink.color=0xff171331.toInt()
            c.drawRoundRect(w*.008f,h*.191f,w*.11f,h*.389f,r*.55f,r*.55f,ink)
            if(counter!=null){
                val count=if(lastRoll===counter)taps else 0
                val value=if(counter.target>0)max(0,counter.target-count) else count
                text(value.toString(),cx,y+h*.029f,if(value>999).065f else .088f,
                    if(counter.target>0)0xff83f6fc.toInt() else gold)
            }else{
                ink.strokeWidth=r*.21f;ink.color=0xffc9bbdf.toInt()
                for(sign in -1..1 step 2)c.drawLine(cx-r*.48f,y-sign*r*.48f,cx+r*.48f,y+sign*r*.48f,ink)
            }
        }
        if(flight)for(i in launches.indices){
            val f=(now-launches[i])/340f
            if(f !in 0f..1f)continue
            val size=r*(if(types[i]>=3)1.28f else .94f)*(1-.55f*f)
            val x=line+w*.61f*f*f
            val top=y-h*(.63f*f-.26f*f*f)
            val tint=if(types[i]%2==1)red else blue
            val alpha=((1f-f*.6f)*255).toInt() shl 24
            dot(x,top,size,alpha or 0xffffff)
            dot(x,top,size*.85f,alpha or (tint and 0xffffff))
            dot(x,top,size*.27f,alpha or (dark and 0xffffff))
        }
        effects?.draw(c,now,arcade.percent)
        if(!paused && !replay)conditions?.draw(c,w,h,good,ok,miss,bonus)
        if(counting && !paused){
            val seconds=((entryTime-playhead)/rate/1000).coerceIn(.001,3.0)
            val number=ceil(seconds).toInt()
            val phase=(seconds-number+1).toFloat()
            val radius=h*.097f
            val cx=w*.5f
            ink.style=Paint.Style.STROKE
            ink.strokeWidth=h*.009f
            ink.color=0xff52496a.toInt()
            c.drawCircle(cx,y,radius,ink)
            ink.color=gold
            c.drawArc(cx-radius,y-radius,cx+radius,y+radius,-90f,360f*phase,false,ink)
            ink.style=Paint.Style.FILL
            text(number.toString(),cx,y+h*.04f,.116f,cream)
        }
        if(replay && !paused){
            val remaining=((resumePoint-playhead)/rate).coerceIn(0.0,2000.0)
            box(0f,h*.42f,w*(1-remaining.toFloat()/2000),h*.44f,gold)
            ink.color=dark
            c.drawRoundRect(w*.39f,h*.46f,w*.61f,h*.56f,r,r,ink)
            text("↶   %.1f s".format(remaining/1000),w*.5f,h*.53f,.054f,cream)
        }
        if(paused){
            val t=if(effects==null)1f else ((SystemClock.uptimeMillis()-pauseAt)/155f).coerceIn(0f,1f)
            c.drawColor(((208*t).toInt() shl 24) or 0x161234)
            if(t<1f)postInvalidateOnAnimation()
            c.save()
            val k=1f-.08f*(1-t)*(1-t)
            c.scale(k,k,w*.5f,h*.5f)
            fun card(x:Float,y0:Float,x2:Float,y2:Float,color:Int){
                ink.color=color;c.drawRoundRect(w*x,h*y0,w*x2,h*y2,h*.04f,h*.04f,ink)
            }
            card(.04f,.04f,.96f,.96f,0xff302957.toInt())
            text("Ⅱ   $score",w*.18f,h*.15f,.061f,cream)
            text((if(english)"$combo Combo     Soul ${arcade.percent}%" else "$combo 连击     魂 ${arcade.percent}%"),w*.48f,h*.145f,.048f,cream)
            text("★${chart.level}",w*.70f,h*.146f,.05f,courseColor(chart.difficulty().course))
            text(if(auto)"AUTO" else if(host.examGauge!=null)ui("段位","Dan") else if(usedRate || pendingRate!=1.0)ui("练习","Practice") else "",w*.845f,h*.145f,.046f,cream)
            val current=playhead.toLong().coerceIn(0,durationMs)
            fun tx(ms:Long)=.1f+.8f*ms/durationMs
            card(.1f,.298f,.9f,.325f,0xff68599e.toInt())
            card(tx(a),.298f,tx(b),.325f,gold)
            dot(w*tx(a),h*.312f,h*.031f,gold);dot(w*tx(b),h*.312f,h*.031f,gold)
            box(w*tx(current)-3,h*.27f,w*tx(current)+3,h*.355f,cream)
            text("A  ${stamp(a)}",w*.18f,h*.25f,.043f,gold)
            text(stamp(current),w*.5f,h*.25f,.043f,cream)
            text("B  ${stamp(b)}",w*.82f,h*.25f,.043f,gold)
            for(i in 0..2){
                val x=.1f+i*.28f
                val f=when(i){0->if(uniform)(speed-30f)/570f else (speed-.25f)/3.75f;1->music/100f;else->pendingRate.toFloat()-.5f}
                val title=when(i){0->if(uniform)(if(english)"Fixed ${speed.toInt()} BPM" else "同速 ${speed.toInt()} BPM") else ui("流速 %.2f×","Scroll %.2f×").format(speed);1->(if(english)"Music $music%" else "音乐 $music%");else->if(host.examGauge!=null)ui("曲速固定","Rate locked") else (if(english)"Rate ${(pendingRate*100).roundToInt()}%" else "曲速 ${(pendingRate*100).roundToInt()}%")}
                text(title,w*(x+.12f),h*.49f,.046f,cream)
                card(x,.566f,x+.24f,.59f,0xff665796.toInt())
                card(x,.566f,x+.24f*f,.59f,blue)
                if(i==2)for(value in host.rates){
                    dot(w*(x+.24f*(value-50)/100),h*.578f,h*.008f,if(value==100)gold else cream)
                }
                dot(w*(x+.24f*f),h*.578f,h*.029f,cream)
            }
            val loopTitle=when{
                host.free->ui("重新选段","Edit bars")
                host.examGauge!=null->ui("段位","Dan")
                loop!=null && a==loop.first && b==loop.last ->ui("退出循环","End loop")
                a==0L && b==durationMs -> ui("拖选 A–B","Drag A–B")
                else ->ui("循环 A–B","Loop A–B")
            }
            for(i in 0..3){
                val x=.075f+i*.22f
                card(x,.72f,x+.19f,.91f,when(i){3->coral;2->violet;else->0xff554988.toInt()})
                text(when(i){0->ui("选曲","Songs");1->if(host.examGauge!=null)ui("重考","Retry") else ui("重开","Restart");2->loopTitle;else->ui("▶  继续","▶  Resume")},w*(x+.095f),h*.836f,.052f,cream)
            }
            c.restore()
        }else invalidate()
    }
}
