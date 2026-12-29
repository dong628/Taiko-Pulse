package dev.taiko.app

import android.graphics.*
import android.view.*
import kotlin.math.*

class Pads(private val host:MainActivity){
    val layout=host.opt("layout")
    val centers=if(layout==0) floatArrayOf(.25f,.75f) else floatArrayOf(.5f)
    val heights=FloatArray(centers.size){.77f}
    val maxRatio=if(layout==1)1.35f else .9f
    private val ratioKey=if(layout==1)"singleRatio" else "ratio"
    var ratio=host.opt(ratioKey,host.opt("ratio",62))/100f
    private val defaults=centers.copyOf()
    private val key="pad$layout"
    init{
        for(i in centers.indices){
            centers[i]=host.opt("$key.x$i",(centers[i]*1000).toInt())/1000f
            heights[i]=host.opt("$key.y$i",770)/1000f
        }
    }
    fun reset(){defaults.copyInto(centers);heights.fill(.77f);ratio=.62f}
    fun save(){
        val edit=host.getSharedPreferences("play",0).edit()
        for(i in centers.indices){
            edit.putInt("$key.x$i",(centers[i]*1000).roundToInt())
            edit.putInt("$key.y$i",(heights[i]*1000).roundToInt())
        }
        edit.putInt(ratioKey,(ratio*100).roundToInt()).apply()
    }
    fun radius(w:Float,h:Float)=min(h*.26f,if(layout==0)w*.22f else w*.45f)*ratio
    fun red(x:Float,y:Float,w:Float,h:Float):Boolean{
        if(layout==2)return abs(x-w/2)<=w*ratio/2
        return centers.indices.any{hypot(x-centers[it]*w,min(0f,y-heights[it]*h))<=radius(w,h)}
    }
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private var oldH=0f
    private lateinit var sea:Shader
    private lateinit var skin:Shader
    fun draw(c:Canvas,w:Float,h:Float){
        c.save();c.clipRect(0f,h*.44f,w,h)
        val p=paint
        if(oldH!=h){
            oldH=h
            sea=LinearGradient(0f,h*.44f,0f,h,0xff23bcca.toInt(),0xff2661bb.toInt(),Shader.TileMode.CLAMP)
            skin=LinearGradient(0f,h*.5f,0f,h,0xffff9160.toInt(),0xfff03059.toInt(),Shader.TileMode.CLAMP)
        }
        p.color=Color.WHITE;p.shader=sea
        c.drawRect(0f,h*.44f,w,h,p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=h*.004f;p.color=0x24ffffff
        val step=h*.22f
        for(i in 0..(w/step).toInt()+1)for(j in 1..4)c.drawCircle(i*step,h,step*j*.36f,p)
        p.style=Paint.Style.FILL
        if(layout==2){
            p.color=Color.WHITE;p.shader=skin;c.drawRect(w*(1-ratio)/2,h*.44f,w*(1+ratio)/2,h,p);p.shader=null
            c.drawRect(w/2-2,h*.44f,w/2+2,h,p)
        }else for(i in centers.indices){
            val x=centers[i]*w;val y=heights[i]*h;val r=radius(w,h)
            p.color=Color.WHITE
            c.drawRoundRect(x-r-5,y-r-5,x+r+5,h+r+5,r+5,r+5,p)
            p.shader=skin;c.drawRoundRect(x-r,y-r,x+r,h+r,r,r,p);p.shader=null
        }
        c.restore()
    }
}

class EditPads(val host:MainActivity):View(host){
    private val pads=Pads(host)
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;isFakeBoldText=true}
    private val drums=Drums(host)
    private var target=-1
    private var dx=0f
    private var dy=0f
    private var test=false
    private val w get()=width.toFloat()
    private val h get()=height.toFloat()
    override fun onDetachedFromWindow(){drums.release();super.onDetachedFromWindow()}
    override fun onWindowFocusChanged(focus:Boolean){
        super.onWindowFocusChanged(focus)
        if(focus)drums.resume() else drums.pause()
    }
    override fun onDraw(c:Canvas){
        c.drawColor(0xff24204e.toInt())
        pads.draw(c,w,h)
        val names=arrayOf(ui("取消","Cancel"),ui("重置","Reset"),if(test)ui("继续编辑","Edit") else ui("试打","Test"),ui("保存","Save"))
        for(i in names.indices){
            pen.color=if(i==3)0xffff5476.toInt() else 0xff483e86.toInt()
            val x=(i+.5f)*w/4
            c.drawRoundRect(x-w*.109f,h*.035f,x+w*.109f,h*.17f,h*.065f,h*.065f,pen)
            pen.color=Color.WHITE;pen.textSize=h*.055f;c.drawText(names[i],x,h*.12f,pen)
        }
        pen.textSize=h*.045f
        c.drawText(if(test)ui("试打","Test") else
            (if(pads.layout==2)ui("分区","Zones") else ui("位置","Position"))+(if(english)"   /   Don ${(pads.ratio*100).roundToInt()}%" else "   /   咚 ${(pads.ratio*100).roundToInt()}%"),w/2,h*.26f,pen)
        if(!test){
            pen.strokeWidth=h*.012f;c.drawLine(w*.14f,h*.35f,w*.86f,h*.35f,pen)
            pen.color=0xffffca50.toInt();c.drawCircle(w*(.14f+.72f*(pads.ratio-.25f)/(pads.maxRatio-.25f)),h*.35f,h*.042f,pen)
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val x=e.getX(e.actionIndex);val y=e.getY(e.actionIndex)
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            target=-1
            if(y<h*.19f){
                when((4*x/w).toInt()){
                    0->host.settings()
                    1->pads.reset()
                    2->test=!test
                    3->{pads.save();host.settings()}
                }
                invalidate();return true
            }
            if(!test && y<h*.44f)target=-2
            else if(!test && pads.layout!=2 && pads.red(x,y,w,h)){
                target=pads.centers.indices.minBy{abs(pads.centers[it]*w-x)}
                dx=pads.centers[target]-x/w;dy=pads.heights[target]-y/h
            }
        }
        if(test && (e.actionMasked==0 || e.actionMasked==5))drums.play(pads.red(x,y,w,h))
        if(!test && (e.actionMasked==0 || e.actionMasked==2)){
            if(target==-2)pads.ratio=(.25f+(pads.maxRatio-.25f)*(x/w-.14f)/.72f).coerceIn(.25f,pads.maxRatio)
            if(target>=0){
                pads.centers[target]=if(pads.layout==1)(x/w+dx).coerceIn(.12f,.88f)
                    else (x/w+dx).coerceIn(.11f+target*.5f,.39f+target*.5f)
                pads.heights[target]=(y/h+dy).coerceIn(.68f,.91f)
            }
            invalidate()
        }
        return true
    }
}
