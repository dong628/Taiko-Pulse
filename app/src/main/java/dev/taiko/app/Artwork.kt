package dev.taiko.app

import android.content.Context
import android.graphics.*
import android.view.View

class Emblem(private val image:Bitmap,private val source:Rect){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bounds=RectF()
    fun draw(canvas:Canvas,x:Float,y:Float,width:Float,height:Float){
        val scale=minOf(width/source.width(),height/source.height())*.5f
        val w=source.width()*scale
        val h=source.height()*scale
        bounds.set(x-w,y-h,x+w,y+h)
        canvas.drawBitmap(image,source,bounds,paint)
    }
}

class Artwork(private val context:Context){
    private fun sheet(id:Int)=BitmapFactory.decodeResource(context.resources,id,BitmapFactory.Options().apply{
        inSampleSize=2;inScaled=false
    })
    private val ranks=sheet(R.drawable.ranks)
    private val words=sheet(R.drawable.judgements)
    private val awards=sheet(R.drawable.medals)
    val medals=listOf(86 to 402,524 to 781,920 to 1180).map{(top,bottom)->
        Emblem(awards,Rect(0,top/2,awards.width,bottom/2))
    }
    private val grades=listOf("SSS","SS","S","A","B","C","D","STAR")
    private val emblems=grades.mapIndexed{i,name->
        val x=i%4
        val y=i/4
        name to Emblem(ranks,Rect(x*ranks.width/4,y*ranks.height/2,(x+1)*ranks.width/4,(y+1)*ranks.height/2))
    }.toMap()
    fun rank(name:String?)=emblems[name]
    val verdicts=listOf(0 to 451,452 to 874,875 to 1254).map{(top,bottom)->
        Emblem(words,Rect(0,top/2,words.width,bottom/2))
    }
}

class Badge(context:Context):View(context){
    var emblem:Emblem?=null
        set(value){field=value;invalidate()}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.WHITE;strokeCap=Paint.Cap.ROUND}
    override fun onDraw(c:Canvas){
        val x=width*.5f;val y=height*.5f
        val art=emblem
        if(art!=null)art.draw(c,x,y,width.toFloat(),height.toFloat())
        else{
            p.strokeWidth=y*.12f
            c.drawLine(x-y*.42f,y,x+y*.42f,y,p)
        }
    }
}
