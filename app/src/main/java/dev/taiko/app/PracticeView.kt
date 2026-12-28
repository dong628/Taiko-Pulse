package dev.taiko.app

import android.graphics.*
import android.os.SystemClock
import android.view.*
import android.widget.*
import kotlin.math.*

private const val GOLD=0xffffd562.toInt()
private const val BLUE=0xff19bce5.toInt()
private const val DARK=0xff241b48.toInt()

private fun Canvas.beat(p:Paint,x:Float,y:Float,r:Float,type:Int){
    val radius=if(type in 3..4 || type==6)r*1.34f else r
    p.color=Color.WHITE;drawCircle(x,y,radius,p)
    p.color=when(type){1,3->coral;2,4->BLUE;else->GOLD}
    drawCircle(x,y,radius*.86f,p)
    if(radius>9){p.color=DARK;drawCircle(x,y,radius*.26f,p)}
}

class ModeArt(host:MainActivity,private val practice:Boolean):View(host){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val u=height/10f
        c.translate(width/2f,height/2f)
        c.rotate(-7f)
        p.color=0x30ffffff
        c.drawCircle(0f,0f,4.8f*u,p)
        if(practice){
            for(i in -1..1){
                val y=i*2.5f*u
                p.color=DARK;c.drawRoundRect(-6*u,y-u,6*u,y+u,u,u,p)
                for(j in -2..2)if(i!=j)c.beat(p,j*2.2f*u,y,u*.81f,1+((i+j) and 1))
            }
        }else{
            for(i in -1..1)c.beat(p,5.3f*i*u,0f,if(i==0)u*3.65f else u*1.48f,if(i==0)1 else 2)
            p.color=DARK
            for(i in listOf(-1,1))c.drawRoundRect(i*1.6f*u-u*.35f,-u,i*1.6f*u+u*.35f,0f,u,u,p)
        }
    }
}

class MeasureAdapter(private val host:MainActivity,private val sheet:PracticeSheet,
                     private val changed:()->Unit):BaseAdapter(){
    override fun getCount()=(sheet.bars.size+sheet.columns-1)/sheet.columns
    override fun getItem(i:Int)=i*sheet.columns
    override fun getItemId(i:Int)=i.toLong()
    override fun getView(i:Int,old:View?,parent:ViewGroup):View=(old as? Lane?:Lane()).apply{
        start=getItem(i);invalidate()
    }
    private inner class Lane:View(host){
        var start=0
        private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{isFakeBoldText=true}
        private var col=0
        init{
            layoutParams=AbsListView.LayoutParams(-1,(resources.displayMetrics.density*(if(resources.configuration.smallestScreenWidthDp>=600)74 else 58)).roundToInt())
            isSoundEffectsEnabled=false
            setOnClickListener{
                if(start+col in sheet.bars.indices){
                    host.click();sheet.select(start+col);notifyDataSetChanged();changed()
                }
            }
        }
        override fun onTouchEvent(e:MotionEvent):Boolean{
            if(e.actionMasked==MotionEvent.ACTION_DOWN)col=(e.x*sheet.columns/width).toInt()
            return super.onTouchEvent(e)
        }
        override fun onDraw(c:Canvas){
            val w=width.toFloat()/sheet.columns
            val h=height.toFloat()
            val y=h*.62f
            for(j in 0 until sheet.columns){
                val i=start+j
                if(i>=sheet.bars.size)break
                val on=i in sheet.first..sheet.last
                val left=j*w
                val a=sheet.bars[i];val len=(sheet.end(i)-a).coerceAtLeast(.001)
                val r=min(h*.154f,w*.034f)
                fun x(t:Double)=left+r*1.4f+((t-a)/len).toFloat()*(w-r*1.65f)
                p.color=if(on)0xff4b397c.toInt() else DARK
                c.drawRect(left,0f,left+w,h*.96f,p)
                p.color=when{!on->0xff52496c.toInt();sheet.anchor==i->coral;else->violet}
                c.drawRect(left,0f,left+w,h*.25f,p)
                p.textSize=h*.21f;p.color=Color.WHITE
                val edge=when(i){sheet.first->"  A";sheet.last->"  B";else->""}
                c.drawText("${i+1}$edge",left+r*.6f,h*.205f,p)
                p.color=0x44ffffff
                for(k in 1..3){val px=x(a+len*k/4);c.drawRect(px,h*.25f,px+1,h*.96f,p)}
                p.color=if(on)GOLD else 0x55ffffff
                c.drawRect(left,0f,left+h*.016f,h*.96f,p)
                c.save();c.clipRect(left,0f,left+w,h)
                for(n in sheet.rows[i]){
                    if(n.type>=5){
                        p.color=GOLD
                        c.drawRoundRect(if(n.time<a)left else x(n.time),y-r*.58f,
                            if(n.end>=a+len)left+w else x(n.end),y+r*.58f,r,r,p)
                    }
                    if(n.time>=a)c.beat(p,x(n.time),y,r,n.type)
                }
                sheet.clip?.let{span->
                    p.color=0xb0241b48.toInt()
                    if(span.first>a)c.drawRect(left,h*.25f,x(span.first.toDouble()).coerceAtMost(left+w),h*.96f,p)
                    if(span.last<a+len)c.drawRect(x(span.last.toDouble()).coerceAtLeast(left),h*.25f,left+w,h*.96f,p)
                }
                c.restore()
            }
        }
    }
}

class StepView(private val host:MainActivity,private val seq:HandSequence):View(host){
    private val pads=Pads(host)
    private val drums=Drums(host)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private val animate=host.motion()
    private var last=0L
    private var moved=0L
    private var original=host.opt("practice.spacing")==1
    private val scroll=host.opt("speed",100)/100.0
    private var travel=0f
    private var correct=true
    private var fx=0f
    private var fy=0f
    fun pause()=drums.pause()
    fun resume()=drums.resume()
    fun close()=drums.release()
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(e.actionMasked!=MotionEvent.ACTION_DOWN && e.actionMasked!=MotionEvent.ACTION_POINTER_DOWN)return true
        fx=e.getX(e.actionIndex);fy=e.getY(e.actionIndex)
        val w=width.toFloat();val h=height.toFloat()
        if(fy<h*.16f){
            host.click()
            when{
                fx<w*.17f->host.quit()
                fx>w*.84f->{seq.restart();last=0;moved=0;invalidate()}
                fx>w*.61f->{
                    original=!original
                    host.setOpt("practice.spacing",if(original)1 else 0)
                    moved=0;invalidate()
                }
            }
            return true
        }
        val red=pads.red(fx,fy,w,h)
        drums.play(red)
        last=SystemClock.uptimeMillis()
        val prev=seq.cursor
        correct=seq.hit(red)
        if(correct){
            travel=if(original && seq.cursor>0)seq.distance(prev,seq.cursor,scroll).toFloat()*w else min(h*.067f,w*.032f)*2.86f
            moved=last
        }
        invalidate();return true
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val now=SystemClock.uptimeMillis()
        val fade=(1f-(now-last)/185f).coerceIn(0f,1f)
        val shift=if(animate)(1f-(now-moved)/85f).coerceIn(0f,1f).pow(3) else 0f
        val r=min(h*.067f,w*.032f);val line=w*.17f;val y=h*.29f
        c.drawColor(DARK)
        p.color=plum;c.drawRect(0f,0f,w,h*.16f,p)
        p.color=Color.WHITE;p.textSize=min(h,w*.49f)*.052f
        c.drawText(ui("‹  选段","‹  Bars"),w*.1f,h*.10f,p)
        c.drawText(ui("重来","Retry"),w*.92f,h*.10f,p)
        p.color=if(original)BLUE else violet
        c.drawRoundRect(w*.625f,h*.018f,w*.825f,h*.136f,r,r,p)
        p.color=Color.WHITE
        c.drawText(if(original)ui("原谱间距","Original") else ui("等距","Even"),w*.725f,h*.10f,p)
        p.textSize=min(h,w*.49f)*.045f
        c.drawText((if(english)"#${seq.round}   ·   ${seq.cursor+1} / ${seq.notes.size}   ·   Miss ${seq.mistakes}" else "第 ${seq.round} 轮     ·     ${seq.cursor+1} / ${seq.notes.size}     ·     错 ${seq.mistakes}"),w*.38f,h*.10f,p)
        p.color=if(fade==0f)Color.WHITE else if(correct)GOLD else coral
        c.drawRect(0f,h*.15f,w*seq.cursor/seq.notes.size,h*.16f,p)
        c.drawCircle(line,y,r*(1.52f+fade*.24f),p)
        p.color=DARK;c.drawCircle(line,y,r*1.39f,p)
        val start=seq.cursor
        val slide=shift*travel.coerceAtMost(w)
        val end=if(original)seq.notes.lastIndex else min(start+(w/(r*2.86f)).toInt()+1,seq.notes.lastIndex)
        for(i in end downTo start){
            val n=seq.notes[i]
            val dx=if(original)seq.distance(start,i,scroll).toFloat()*w else (i-start)*r*2.86f
            val x=line+dx+slide
            if(x>w+r*2)continue
            if(original && n.type>=5){
                p.color=GOLD
                val tail=x+((n.end-n.time)*abs(n.speed)*scroll*w).toFloat()
                c.drawRoundRect(x,y-r*.6f,tail,y+r*.6f,r,r,p)
            }
            c.beat(p,x,y,r,n.type)
        }
        pads.draw(c,w,h)
        if(fade>0f){
            p.color=if(correct)Color.WHITE else coral;p.alpha=(fade*255).toInt()
            p.style=Paint.Style.STROKE;p.strokeWidth=r*.12f
            c.drawCircle(fx,fy,r*(2-fade),p)
            p.style=Paint.Style.FILL;postInvalidateOnAnimation()
        }
    }
}
