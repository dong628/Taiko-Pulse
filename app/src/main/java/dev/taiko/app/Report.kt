package dev.taiko.app

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

private val white=Color.WHITE
private val butter=0xffffdb59.toInt()
private val ice=0xff69e5fa.toInt()
private val pink=0xffff7290.toInt()
private val muted=0xffc6bde6.toInt()
private val navy=0xff211844.toInt()

class Report(context:MainActivity,private val r:Results,private val auto:Boolean,
             private val record:String,private val improved:Boolean):View(context){
    var phase=1f
        set(value){field=value;invalidate()}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER}
    private val heavy=Typeface.create("sans-serif-black",Typeface.NORMAL)
    private val bold=Typeface.DEFAULT_BOLD
    private val colors=intArrayOf(butter,ice,pink)
    private val symbols=context.art.verdicts
    private val englishVerdicts=arrayOf("GREAT","OK","MISS")
    private val rank=context.art.rank(r.rating)
    private val figures=intArrayOf(r.good,r.ok,r.miss)
    private val accents=intArrayOf(0xffffae37.toInt(),0xff3cc4ed.toInt(),0xffff4e79.toInt())
    private val gradients=arrayOfNulls<Shader>(3)
    private val detail=buildList{
        add(ui("最大连击","Max combo") to r.best.toString());add(ui("连打","Roll") to r.bonus.toString())
        if(!auto){
            add(ui("早","Early") to r.early.toString());add(ui("晚","Late") to r.late.toString())
            add(ui("偏差 / ms","Offset / ms") to if(r.good+r.ok==0)"—" else "%+.1f".format(r.average))
        }
    }
    private val peak=max(1,r.histogram.maxOrNull()?:0)
    private val score="%,d".format(r.score)
    private val rate="%.2f%%".format(r.accuracy)
    private val soul=(if(english)"Soul  ${r.soul}%" else "魂  ${r.soul}%")
    private val path=Path()
    private var u=1f
    private val w get()=width.toFloat()
    private val h get()=height.toFloat()
    private val panel get()=w*.355f
    private val tile get()=(w-panel-3*u)/3
    private val tall get()=h*.676f
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        u=min(w/100f,h/24f)
        for(i in 0..2)gradients[i]=LinearGradient(0f,0f,tile*.4f,tall,colors[i],accents[i],Shader.TileMode.CLAMP)
    }
    init{
        contentDescription=(if(english)"${r.rating} $score, Great ${r.good}, OK ${r.ok}, Miss ${r.miss}, Accuracy $rate." else "${r.rating} $score，良 ${r.good}，可 ${r.ok}，不可 ${r.miss}，精度 $rate。")+
            detail.joinToString(ui("，",", ")){it.first+it.second}
    }
    private fun step(start:Float,span:Float)=((phase-start)/span).coerceIn(0f,1f)
    private fun ease(t:Float)=1-(1-t)*(1-t)*(1-t)
    private fun label(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int,limit:Float,thick:Boolean=false){
        p.color=color;p.typeface=if(thick)heavy else bold;p.textSize=size
        val length=p.measureText(s)
        if(length>limit)p.textSize*=limit/length
        c.drawText(s,x,y-(p.ascent()+p.descent())*.5f,p)
    }
    override fun onDraw(c:Canvas){
        drawScore(c)
        for(i in 0..2)drawVerdict(c,i)
        val k=ease(step(.25f,.29f))
        if(k>0f){
            c.save();c.translate(panel+u,(tall+u)+h*.13f*(1-k))
            val size=(w-panel-u)/detail.size
            val height=h-tall-u
            p.color=navy;c.drawRoundRect(0f,0f,w-panel-u,height,1.65f*u,1.65f*u,p)
            for(i in detail.indices){
                val mid=(i+.5f)*size
                if(i!=0){
                    p.color=0x45ffffff;p.strokeWidth=u*.12f
                    c.drawLine(i*size,height*.23f,i*size,height*.77f,p)
                }
                val rise=1-ease(step(.26f+i*.025f,.23f))
                label(c,detail[i].first,mid,height*.29f+rise*u,height*.245f,muted,size*.91f)
                label(c,detail[i].second,mid,height*.68f+rise*u,height*.39f,white,size*.90f,true)
            }
            c.restore()
        }
    }
    private fun drawVerdict(c:Canvas,i:Int){
        val at=.045f+i*.068f
        val t=step(at,.32f)
        if(t<=0f)return
        val f=ease(t)
        val x=panel+u+i*(tile+u)
        val sc=.83f+.17f*f+.045f*sin(PI*t).toFloat()
        c.save()
        c.translate(x,tall*(1-f)*.3f)
        c.scale(sc,sc,tile/2,tall/2)
        val radius=u*2.2f
        path.reset();path.addRoundRect(0f,0f,tile,tall,radius,radius,Path.Direction.CW)
        c.clipPath(path)
        p.color=white;p.shader=gradients[i];c.drawPaint(p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=u*.35f;p.color=0x46ffffff
        for(ring in 1..7)c.drawCircle(tile*.96f,tall*1.14f,(ring*1.17f+f)*u,p)
        p.style=Paint.Style.FILL
        val shine=step(.39f+i*.07f,.32f)
        if(shine in .001f.. .999f){
            c.save();c.translate(tile*(shine*1.9f-.4f),0f);c.skew(-.35f,0f)
            p.color=0x57ffffff;c.drawRect(0f,0f,tile*.18f,tall,p)
            c.drawRect(tile*.21f,0f,tile*.24f,tall,p);c.restore()
        }
        val tag=tall*.268f
        val punch=1+.12f*sin(PI*step(at+.06f,.28f)).toFloat()
        if(english)label(c,englishVerdicts[i],tile*.5f,tag,tall*.22f*punch,navy,tile*.89f,true)
        else symbols[i].draw(c,tile*.5f,tag,tile*.89f*punch,tall*.415f*punch)
        val count=ease(step(at+.04f,.38f))
        val number=if(count>=1)figures[i] else (count*figures[i]).toInt()
        label(c,number.toString(),tile/2,tall*.702f,tall*.46f,navy,tile*.88f,true)
        c.restore()
    }
    private fun drawScore(c:Canvas){
        p.color=navy;c.drawRoundRect(0f,0f,panel,h,u*2.1f,u*2.1f,p)
        val t=ease(step(.06f,.5f))
        val mark=step(.35f,.36f)
        val cx=panel*.205f;val cy=h*.233f
        val r0=min(panel*.15f,h*.185f)
        p.style=Paint.Style.STROKE;p.strokeWidth=u*.36f;p.color=0x42ffffff
        c.drawCircle(cx,cy,r0,p)
        p.color=butter;p.strokeCap=Paint.Cap.ROUND
        c.drawArc(cx-r0,cy-r0,cx+r0,cy+r0,-90f,(3.6*r.accuracy*t).toFloat(),false,p)
        p.style=Paint.Style.FILL;p.strokeCap=Paint.Cap.BUTT
        val stamp=ease(mark)+.16f*sin(PI*mark).toFloat()
        if(stamp>0){
            c.save();c.scale(stamp,stamp,cx,cy);c.rotate(-12f*(1-stamp),cx,cy)
            if(rank!=null)rank.draw(c,cx,cy,r0*2.14f,r0*2.05f)
            else label(c,r.rating,cx,cy,r0*1.02f,butter,1.68f*r0,true);c.restore()
        }
        val num=if(t==1f)score else "%,d".format((r.score*t).roundToInt())
        label(c,num,panel*.661f,h*.16f,h*.18f,white,panel*.584f,true)
        label(c,rate,panel*.661f,h*.342f,h*.122f,ice,panel*.56f,true)
        val barX=panel*.36f;val barW=panel*.58f
        label(c,soul,panel*.19f,h*.514f,h*.087f,white,panel*.31f)
        val progress=ease(step(.1f,.47f))*r.soul/100
        for(i in 0..39){
            val x=barX+i*barW/40
            p.color=when{(i+1)>40*progress->0xff50466d.toInt();i*2.5>=r.clearAt->butter;else->coral}
            c.drawRect(x,h*.48f,x+barW*.02f,h*.55f,p)
        }
        val threshold=barX+barW*r.clearAt/100
        p.color=white;c.drawRect(threshold-1,h*.463f,threshold+1,h*.568f,p)
        label(c,record,panel/2,h*(if(auto).77f else .645f),h*(if(auto).11f else .08f),
            if(improved)butter else muted,panel*.94f)
        if(auto)return
        val gap=panel*.88f/21
        val y=h*.904f
        val halfWidth=gap*(r.timing.goodMs/10).toFloat()
        p.color=0x1effffff;c.drawRect(panel*.5f-halfWidth,h*.72f,panel*.5f+halfWidth,y,p)
        for(i in r.histogram.indices){
            val x=panel*.06f+i*gap
            val scale=h*.178f/peak*ease(step(.22f+i*.008f,.31f))
            p.color=ice
            c.drawRect(x,y-r.histogram[i]*scale,x+gap*.88f,y,p)
            p.color=butter
            c.drawRect(x,y-r.goodBins[i]*scale,x+gap*.88f,y,p)
        }
        p.color=0x80ffffff.toInt();p.strokeWidth=1.5f;c.drawLine(panel*.06f,y,panel*.94f,y,p)
        for(i in 0..2)label(c,when(i){0->"−100";1->"0 ms";else->"+100"},panel*(.12f+.38f*i),h*.952f,h*.064f,muted,panel*.25f)
    }
}
