package dev.taiko.app

import android.content.Context
import android.graphics.*
import android.view.View
import android.graphics.drawable.GradientDrawable

val plum=0xff342563.toInt()
val coral=0xffea396b.toInt()
val violet=0xff7451df.toInt()
fun pill(color:Int,r:Float)=GradientDrawable().apply{setColor(color);cornerRadius=r}

class Festival(context:Context,moving:Boolean=false):View(context){
    private val animateScene=moving && context.motion()
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val matrix=Matrix()
    private lateinit var gradient:LinearGradient
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        gradient=LinearGradient(-w*.16f,0f,w*1.16f,h.toFloat(),
            intArrayOf(0xff362666.toInt(),0xff7750d5.toInt(),0xffed749a.toInt()),null,Shader.TileMode.CLAMP)
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val t=if(animateScene)android.os.SystemClock.uptimeMillis()/1000.0 else 0.0
        val drift=kotlin.math.sin(t*.21).toFloat()
        matrix.setTranslate(drift*w*.15f,0f)
        gradient.setLocalMatrix(matrix)
        p.alpha=255;p.shader=gradient;c.drawPaint(p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=h*.014f;p.color=0x22ffffff
        val wave=((t/10)%1).toFloat()
        for(i in 0..9){
            p.alpha=when(i){0->(34*wave).toInt();9->(34*(1-wave)).toInt();else->34}
            c.drawCircle(w*(.12f+.05f*drift),h*1.08f,h*(.16f+(i+wave)*.081f),p)
        }
        p.style=Paint.Style.FILL
        for(i in 0..80){
            val k=1+i%3
            val x=(((i*47%101)/101.0+t*.003*k)%1).toFloat()*(w+h*.1f)-h*.05f
            val y=(((i*i*17%103)/103.0+t*.009*k)%1).toFloat()*h*1.1f-h*.05f
            p.color=if(i%3==0)0x60ffda60 else 0x44ffffff
            c.save();c.rotate(i*31f+(t*5*k%360).toFloat(),x,y)
            c.drawRect(x,y,x+h*.013f,y+h*.029f,p);c.restore()
        }
        if(animateScene && isShown && windowVisibility==VISIBLE)postInvalidateDelayed(16)
    }
}

class Crest(context:Context,val seed:Int,val symbol:String="祭"):View(context){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val r=minOf(width,height)*.46f
        c.translate(width/2f,height/2f)
        fun disk(s:Float,color:Int){p.color=color;c.drawCircle(0f,0f,r*s,p)}
        disk(1f,Color.WHITE);disk(.95f,plum)
        for(i in 0..35){
            p.color=if(i%3==0)0xffffca47.toInt() else Color.WHITE
            c.drawCircle(0f,r*.87f,r*.022f,p);c.rotate(10f)
        }
        disk(.79f,Color.WHITE)
        val hue=Math.floorMod(seed,360).toFloat()
        val top=if(seed==0)0xffffb747.toInt() else Color.HSVToColor(floatArrayOf(hue,.68f,.97f))
        val bottom=if(seed==0)coral else Color.HSVToColor(floatArrayOf((hue+65)%360,.82f,.8f))
        p.shader=LinearGradient(0f,-r,0f,r,top,bottom,Shader.TileMode.CLAMP)
        disk(.745f,Color.WHITE);p.shader=null
        p.color=0x55ffffff
        for(i in 0..6){
            val y=(i-3)*.14f*r
            val l=kotlin.math.sqrt(.48f*r*r-y*y)
            c.drawRect(-l,y,l,y+.024f*r,p)
        }
        p.color=Color.WHITE;p.textSize=r*.92f;p.isFakeBoldText=true;p.textAlign=Paint.Align.CENTER
        c.rotate(-9f);c.drawText(symbol,0f,r*.31f,p)
    }
}

fun View.pressFeedback(){
    if(!context.motion())return
    fun scale(value:Float)=android.animation.ObjectAnimator.ofPropertyValuesHolder(this,
        android.animation.PropertyValuesHolder.ofFloat("scaleX",value),
        android.animation.PropertyValuesHolder.ofFloat("scaleY",value)).apply{
        duration=if(value<1f)65 else 165
        if(value==1f)interpolator=android.view.animation.OvershootInterpolator(1.6f)
    }
    stateListAnimator=android.animation.StateListAnimator().apply{
        addState(intArrayOf(android.R.attr.state_pressed),scale(.93f))
        addState(intArrayOf(),scale(1f))
    }
}

class Mark(private val kind:String,private val ink:Int,private val active:Boolean=true):android.graphics.drawable.Drawable(){
    private val outline=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=ink;style=Paint.Style.STROKE;strokeWidth=2f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND
    }
    private val p=Paint()
    override fun draw(c:Canvas){
        // Canvas.restore() does not restore Paint. Each redraw starts with the outline.
        p.set(outline)
        c.save();c.translate(bounds.left.toFloat(),bounds.top.toFloat());c.scale(bounds.width()/32f,bounds.height()/32f)
        fun line(vararg xy:Int){
            val path=Path()
            for(i in xy.indices step 2)if(i==0)path.moveTo(xy[i].toFloat(),xy[i+1].toFloat())
                else path.lineTo(xy[i].toFloat(),xy[i+1].toFloat())
            c.drawPath(path,p)
        }
        fun disc(x:Float,y:Float,r:Float,fill:Int){
            p.style=Paint.Style.FILL;p.color=Color.WHITE;c.drawCircle(x,y,r,p)
            p.color=fill;c.drawCircle(x,y,r*.79f,p)
            p.color=plum;c.drawCircle(x,y,r*.26f,p)
            p.style=Paint.Style.STROKE;p.color=ink
        }
        val red=0xffff495f.toInt()
        val blue=0xff27caef.toInt()
        when(kind){
            "收藏","已收藏"->{
                val star=Path()
                for(i in 0..9){
                    val angle=Math.PI*i/5
                    val radius=if(i%2==0)13.6 else 7.3
                    val x=16+(kotlin.math.sin(angle)*radius).toFloat()
                    val y=17-(kotlin.math.cos(angle)*radius).toFloat()
                    if(i==0)star.moveTo(x,y) else star.lineTo(x,y)
                }
                star.close()
                p.pathEffect=CornerPathEffect(1.65f)
                if(kind=="已收藏"){
                    p.style=Paint.Style.FILL;p.color=0xffffd443.toInt()
                    c.drawPath(star,p)
                    p.style=Paint.Style.STROKE;p.color=ink
                }
                c.drawPath(star,p);p.pathEffect=null;p.style=Paint.Style.STROKE
            }
            "严判"->{
                c.drawCircle(16f,16f,10f,p)
                line(16,2,16,9);line(16,23,16,30);line(2,16,9,16);line(23,16,30,16)
                if(active){p.style=Paint.Style.FILL;p.color=honey}
                c.drawCircle(16f,16f,4f,p)
            }
            "自动重开"->{
                p.strokeWidth=3f
                c.drawArc(5f,5f,27f,27f,-145f,294f,false,p)
                line(6,3,6,11,14,11)
            }
            "自动结束","继续游戏"->{
                c.drawCircle(16f,16f,13f,p)
                p.style=Paint.Style.FILL
                if(kind=="自动结束"){
                    p.color=red;c.drawRoundRect(10f,10f,22f,22f,2f,2f,p)
                }else{
                    p.color=aqua
                    c.drawPath(Path().apply{moveTo(12f,9f);lineTo(23f,16f);lineTo(12f,23f);close()},p)
                }
            }
            "可血条","不可血条"->{
                val heart=Path().apply{
                    moveTo(16f,28f)
                    cubicTo(9f,22f,2f,17f,2f,10.8f)
                    cubicTo(2f,3.2f,11f,1.6f,16f,8f)
                    cubicTo(21f,1.6f,30f,3.2f,30f,10.8f)
                    cubicTo(30f,17f,23f,22f,16f,28f)
                    close()
                }
                p.style=Paint.Style.FILL;p.color=if(kind=="可血条")blue else red
                c.drawPath(heart,p)
                p.style=Paint.Style.STROKE;p.color=ink;p.strokeWidth=1.6f;c.drawPath(heart,p)
                p.color=plum;p.strokeWidth=2.8f
                if(kind=="可血条")line(9,15,13,15,15,11,18,19,20,15,23,15)
                else {line(12,11,20,19);line(20,11,12,19)}
            }
            "小音符"->{
                disc(10f,17f,8.5f,red);disc(26f,17f,4.7f,red)
                line(14,5,22,5,20,3);line(22,5,20,7)
            }
            "自动"->{
                c.drawRoundRect(4f,9f,28f,26f,6f,6f,p)
                line(16,9,16,4);line(13,4,19,4);line(1,15,1,20);line(31,15,31,20)
                p.style=Paint.Style.FILL;p.color=0xffffd366.toInt()
                val play=Path().apply{moveTo(13f,13f);lineTo(21f,17.5f);lineTo(13f,22f);close()}
                c.drawPath(play,p);p.style=Paint.Style.STROKE;p.color=ink
            }
            "翻转"->{
                disc(8f,16f,6.9f,red);disc(24f,16f,6.9f,blue)
                repeat(2){
                    line(7,6,11,4,21,4,25,6,24,2);line(25,6,21,7)
                    c.rotate(180f,16f,16f)
                }
            }
            "随机"->{
                c.rotate(-12f,16f,16f)
                p.style=Paint.Style.FILL;c.drawRoundRect(4f,4f,28f,28f,5f,5f,p)
                p.color=red
                c.drawCircle(10f,10f,3f,p);c.drawCircle(22f,22f,3f,p)
                p.color=blue
                c.drawCircle(22f,10f,3f,p);c.drawCircle(10f,22f,3f,p)
                p.color=plum;c.drawCircle(16f,16f,2.7f,p)
                p.color=ink;p.style=Paint.Style.STROKE
            }
            "自动连打"->{
                line(3,6,10,13);line(16,2,13,12);line(28,6,21,13)
                p.style=Paint.Style.FILL;p.color=0xffffca49.toInt()
                c.drawRoundRect(2f,16f,30f,27f,5.5f,5.5f,p)
                p.color=plum;for(i in 0..2)c.drawCircle(8f+8*i,21.5f,1.8f,p)
                p.style=Paint.Style.STROKE;p.color=ink
            }
            "流速"->{
                line(4,8,12,16,4,24);line(12,8,20,16,12,24);line(20,8,28,16,20,24)
            }
            "曲速"->{
                c.drawCircle(16f,16f,13f,p)
                line(13,10,22,16,13,22,13,10)
            }
            "同速"->{
                line(2,7,26,7,23,4);line(26,7,23,10)
                line(2,25,26,25,23,22);line(26,25,23,28)
                disc(6f,16f,4.4f,red);disc(16f,16f,4.4f,blue);disc(26f,16f,4.4f,red)
            }
            "随机选曲"->{
                line(3,8,9,8,21,24,28,24,24,20);line(28,24,24,28)
                line(3,24,9,24,13,19);line(19,13,23,8,28,8,24,4);line(28,8,24,12)
            }
            "设置"->for(i in 0..1){line(4,10,8,10);c.drawCircle(11f,10f,3f,p);line(14,10,28,10);c.rotate(180f,16f,16f)}
            "导入"->{line(16,3,16,20);line(9,13,16,20,23,13);line(4,20,4,27,28,27,28,20)}
            "刷新"->{c.drawArc(5f,5f,27f,27f,-45f,290f,false,p);line(19,9,25,9,25,3)}
            "返回"->line(20,5,9,16,20,27)
            "循环"->{line(5,16,5,9,27,9,22,4);c.rotate(180f,16f,16f);line(5,16,5,9,27,9,22,4)}
        }
        c.restore()
    }
    override fun setAlpha(a:Int){outline.alpha=a;invalidateSelf()}
    override fun setColorFilter(f:ColorFilter?){outline.colorFilter=f;invalidateSelf()}
    override fun getOpacity()=PixelFormat.TRANSLUCENT
}

class IconButton(context:Context,val name:String,val ink:Int):View(context){
    private val mark=Mark(name,ink)
    private val filled=if(name=="收藏")Mark("已收藏",ink) else null
    init{contentDescription=iconLabel(name);tooltipText=iconLabel(name);pressFeedback()}
    override fun onDraw(c:Canvas){
        val r=minOf(width,height)/3
        val mark=if(isSelected)filled?:this.mark else this.mark
        mark.setBounds(width/2-r,height/2-r,width/2+r,height/2+r)
        mark.draw(c)
    }
}

class PulseSky(context:Context):View(context){
    private val moving=context.motion()
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
    private lateinit var sky:LinearGradient
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        sky=LinearGradient(0f,0f,w.toFloat(),h*.7f,
            intArrayOf(0xff072f57.toInt(),0xff111039.toInt(),0xff361244.toInt()),
            null,Shader.TileMode.CLAMP)
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val t=if(moving)android.os.SystemClock.uptimeMillis()/1000.0 else 0.0
        ink.shader=sky;ink.alpha=255;c.drawPaint(ink);ink.shader=null
        c.save()
        c.skew(-.58f,0f)
        for(i in 0..45){
            val x=(((i*.618+t*.018)%1)*(w+h)).toFloat()
            ink.color=if(i%2==0)0x0b00edff else 0x0cff5081
            c.drawRect(x,0f,x+h*(if(i%5==0).095f else .006f),h,ink)
        }
        for(i in 0..49){
            val x=(((i*.347+t*(1+i%3)*.06)%1)*(w+h)).toFloat()
            val y=(i*37%51)*h/51
            ink.color=if(i%2==0)0x5500efff else 0x55ff4160
            c.drawRect(x,y,x+h*(.02f+.035f*(i%4)),y+h*.005f,ink)
        }
        c.restore()
        if(moving && isShown && windowVisibility==VISIBLE)postInvalidateOnAnimation()
    }
}
