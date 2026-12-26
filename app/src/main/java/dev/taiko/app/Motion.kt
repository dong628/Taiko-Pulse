package dev.taiko.app

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.*
import kotlin.math.*

fun Context.motion()=ValueAnimator.areAnimatorsEnabled() &&
    getSharedPreferences("play",0).getInt("motion",1)==1

fun View.arrive(delay:Long=0,dx:Int=0,dy:Int=12,zoom:Float=.97f,spin:Float=0f){
    if(!context.motion())return
    val dp=resources.displayMetrics.density
    animate().cancel()
    translationX=dp*dx;translationY=dp*dy;scaleX=zoom;scaleY=zoom;rotation=spin;alpha=0f
    animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f).rotation(0f).alpha(1f)
        .setStartDelay(delay).setDuration(320).setInterpolator(PathInterpolator(.16f,.88f,.26f,1f)).start()
}

fun View.pop(){
    if(!context.motion())return
    animate().cancel()
    scaleX=.88f;scaleY=.88f
    animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(280)
        .setInterpolator(OvershootInterpolator(2.6f)).start()
}

// A single time source drives all the choreographed layers of the result.
class Tally(private val board:Report,private val strip:SectionBar?,private val burst:Ribbons?){
    private val progress=ValueAnimator.ofFloat(0f,1f).apply{
        duration=1350
        interpolator=LinearInterpolator()
        addUpdateListener{frame->
            val t=frame.animatedFraction
            board.phase=t
            strip?.reveal=((t-.14f)/.65f).coerceIn(0f,1f)
            burst?.phase=t
        }
    }
    fun play(){
        if(!board.context.motion())return
        board.setOnClickListener{progress.end()}
        board.isSoundEffectsEnabled=false
        board.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){}
            override fun onViewDetachedFromWindow(v:View){progress.cancel()}
        })
        progress.start()
    }
}

class Ribbons(context:Context):View(context){
    var phase=1f
        set(v){field=v;invalidate()}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val palette=intArrayOf(0xffffd454.toInt(),0xff78ebff.toInt(),coral,Color.WHITE,0xffb3a1ff.toInt())
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        for(i in 0 until 68){
            val t=(phase-.33f-(i%7)*.016f)*1.85f
            if(t !in 0f..1f)continue
            val x=w*(.035f+t*(.05f+i*37%67*.009f))
            val y=h*(.8f-(2.5f+i*17%29*.061f)*t+4.1f*t*t)
            p.color=palette[i%palette.size];p.alpha=(225*(1f-t*t)).toInt()
            c.save()
            c.translate(if(i%2==0)x else w-x,y)
            c.rotate(i*43f+t*650)
            c.drawRect(-h*.007f,-h*.017f,h*.007f,h*.017f,p)
            c.restore()
        }
    }
}
