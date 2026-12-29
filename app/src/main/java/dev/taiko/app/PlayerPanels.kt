package dev.taiko.app

import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

internal const val honey=0xffffd86a.toInt()
internal const val aqua=0xff75f2dd.toInt()
private const val pale=0xffc9c4f2.toInt()
private const val rose=0xffff849f.toInt()

internal fun surface(start:Int,end:Int,r:Float)=GradientDrawable(
    GradientDrawable.Orientation.TL_BR,intArrayOf(start,end)
).apply{cornerRadius=r;setStroke(2,0x33ffffff)}

internal fun passColor(tier:Int)=when(tier){
    2->0xffffcd39.toInt()
    1->0xffff4749.toInt()
    else->Color.WHITE
}
internal fun danColors(tier:Int,mark:Int)=when{
    tier==0->intArrayOf(0xff16687c.toInt(),0xff25214e.toInt(),0xff433579.toInt())
    mark==2->intArrayOf(0xffff8f99.toInt(),0xffffd675.toInt(),0xffd9fc94.toInt(),0xff7cf6ef.toInt(),0xffadbbff.toInt(),0xffec97ff.toInt())
    mark==1->intArrayOf(0xffe6a32f.toInt(),0xfffff3a6.toInt(),0xffffc248.toInt())
    else->intArrayOf(0xffdee6fa.toInt(),Color.WHITE,0xffc4cde0.toInt())
}

// One plate for course previews, unlocked titles, and the player card.
internal class DanPlate(host:MainActivity,private val title:String,private val tier:Int,private val mark:Int,private val compact:Boolean=false):View(host){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.DEFAULT_BOLD}
    private val accent=if(tier>0)plum else aqua
    private val edge=Path()
    private lateinit var fill:Shader
    init{contentDescription=title+if(tier>0)" "+listOf("","FC","AP")[mark]+if(tier==2)ui("金合格","Gold pass") else ui("赤合格","Red pass") else ""}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        fill=LinearGradient(0f,0f,w.toFloat(),h.toFloat(),danColors(tier,mark),null,Shader.TileMode.CLAMP)
        val x=w*.49f;val y=minOf(h*.47f,w*.23f)
        edge.reset()
        edge.moveTo(-x,0f);edge.lineTo(-x+y*.55f,-y);edge.lineTo(x-y*.55f,-y)
        edge.lineTo(x,0f);edge.lineTo(x-y*.55f,y);edge.lineTo(-x+y*.55f,y);edge.close()
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=minOf(height.toFloat(),w*.49f)
        c.translate(w/2,height/2f)
        p.style=Paint.Style.FILL;p.shader=fill;c.drawPath(edge,p);p.shader=null
        p.style=Paint.Style.STROKE;p.color=accent;p.strokeWidth=h*.044f;c.drawPath(edge,p)
        c.save();c.scale(.94f,.83f);p.strokeWidth=h*.012f;c.drawPath(edge,p);c.restore()
        p.style=Paint.Style.FILL
        for(sign in listOf(-1,1)){
            c.save();c.translate(w*.37f*sign,0f);c.rotate(45f)
            c.drawRect(-h*.064f,-h*.064f,h*.064f,h*.064f,p);c.restore()
        }
        val showPass=tier>0 && !compact
        p.textSize=h*if(showPass).44f else .55f
        p.textSize*=minOf(1f,w*.62f/p.measureText(title).coerceAtLeast(1f))
        p.color=if(tier==0)Color.WHITE else plum
        if(compact && tier>0){
            p.style=Paint.Style.STROKE;p.strokeWidth=h*.066f
            c.drawText(title,0f,-(p.ascent()+p.descent())/2,p)
            p.style=Paint.Style.FILL;p.color=passColor(tier)
        }
        c.drawText(title,0f,(if(showPass)-h*.133f else 0f)-(p.ascent()+p.descent())/2,p)
        if(showPass){
            p.color=plum
            c.drawRoundRect(-w*.19f,h*.09f,w*.19f,h*.397f,h*.08f,h*.08f,p)
            p.textSize=h*.242f
            p.color=passColor(tier)
            c.drawText(ui("合格","PASS"),0f,h*.24f-(p.ascent()+p.descent())/2,p)
        }
    }
}

internal class PlayerPanels(val host:MainActivity){
    private val scale=host.resources.displayMetrics.density*
        (host.resources.configuration.screenHeightDp/360f).coerceIn(.86f,1.65f)
    fun dp(n:Int)=(n*scale).toInt()
    fun line(parent:LinearLayout,height:Int,shade:Int=0,gap:Int=4):LinearLayout{
        val row=LinearLayout(host).apply{
            gravity=Gravity.CENTER_VERTICAL
            if(shade!=0)background=pill(shade,dp(10).toFloat())
            setPadding(dp(6),0,dp(6),0)
        }
        parent.addView(row,LinearLayout.LayoutParams(-1,dp(height)).apply{bottomMargin=dp(gap)})
        return row
    }
    fun cell(row:LinearLayout,s:String,weight:Float,color:Int=Color.WHITE,size:Int=14,start:Boolean=false):TextView{
        val v=TextView(host).apply{
            text=s;setTextColor(color);typeface=Typeface.DEFAULT_BOLD
            gravity=Gravity.CENTER_VERTICAL or if(start)Gravity.START else Gravity.CENTER_HORIZONTAL
            setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,dp(size).toFloat())
            if(!start)setAutoSizeTextTypeUniformWithConfiguration(dp(8),dp(size),1,android.util.TypedValue.COMPLEX_UNIT_PX)
        }
        row.addView(v,LinearLayout.LayoutParams(0,-1,weight))
        return v
    }
    fun stats(parent:LinearLayout,label:String,n:MedalCount?,accent:Int=Color.WHITE,onTap:(()->Unit)?=null){
        val row=line(parent,if(n==null)27 else 37,if(n==null)0 else 0x20ffffff)
        val size=if(n==null)12 else 15
        val name=cell(row,label,1.3f,Color.WHITE,size)
        if(n!=null)name.background=pill(accent,dp(10).toFloat())
        cell(row,n?.total?.toString()?:ui("谱面","Charts"),1f,pale,size)
        cell(row,n?.clear?.toString()?:ui("通关","Clear"),1f,aqua,size)
        cell(row,n?.fc?.toString()?:"FC",1f,rose,size)
        cell(row,n?.ap?.toString()?:"AP",1f,honey,size)
        if(onTap!=null){
            cell(row,"›",.26f,pale,19)
            row.pressFeedback();row.setOnClickListener{host.click();onTap()}
        }else cell(row,"",.26f)
    }
    fun course(parent:LinearLayout,plan:Exam,results:List<Results> = emptyList()){
        val done=results.isNotEmpty()
        for((i,s) in plan.songs.withIndex()){
            val r=results.getOrNull(i)
            val row=line(parent,if(done)29 else 30,0x21ffffff,2)
            cell(row,"%02d".format(i+1),.45f,pale,12)
            val d=s.entry.levels.first{it.course==s.course}
            val level=cell(row,"★${d.stars}",.72f,Color.WHITE,13)
            level.background=pill(courseColor(s.course),dp(9).toFloat())
            val name=cell(row,"   "+if(s.hidden && !done)"? ? ?" else s.entry.title,3.7f,Color.WHITE,15,true)
            if(r!=null){
                name.text="  ${s.entry.title}"
                cell(row,"%,d".format(r.score),1.65f,honey,14)
                cell(row,r.rating,.72f,aqua,15)
                val detail=line(parent,17,gap=2)
                cell(detail,ui("良","Great")+"  ${r.good}",1f,honey,12)
                cell(detail,ui("可","OK")+"  ${r.ok}",1f,aqua,12)
                cell(detail,ui("不可","Miss")+"  ${r.miss}",1f,rose,12)
                cell(detail,ui("连打","Roll")+"  ${r.bonus}",1f,pale,12)
            }
            row.arrive(i*40L,12,0)
        }
        val header=line(parent,19,gap=1)
        cell(header,ui("条件","Target"),1f,pale,12)
        if(done)cell(header,ui("本次","Result"),1.5f,pale,12)
        cell(header,ui("合格","Pass"),1.5f,rose,12)
        cell(header,ui("金合格","Gold"),1.5f,honey,12)
        fun requirement(label:String,limits:List<Limit>,values:List<Int>,upper:Boolean=false,percent:Boolean=false){
            for(indices in limits.indices.chunked(3)){
                val row=line(parent,22,0x26000000,2)
                cell(row,label,1f,Color.WHITE,12)
                if(done){
                    val result=LinearLayout(host)
                    row.addView(result,LinearLayout.LayoutParams(0,-1,1.5f))
                    for(i in indices){
                        val v=values[i];val limit=limits[i]
                        fun meets(bound:Int)=if(upper)v<bound else v>=bound
                        cell(result,v.toString(),1f,when{meets(limit.gold)->honey;meets(limit.red)->aqua;else->rose},12)
                    }
                }
                cell(row,targetLabel(indices.map{limits[it].red},upper,percent),1.5f,Color.WHITE,12)
                cell(row,targetLabel(indices.map{limits[it].gold},upper,percent),1.5f,honey,12)
            }
        }
        requirement(ui("魂","Soul"),listOf(plan.gauge),results.takeLast(1).map{it.soul},percent=true)
        for(rule in plan.rules){
            val values=results.map{rule.value(it)}
            requirement(rule.label,rule.limits,if(rule.limits.size==1)listOf(values.sum()) else values,rule.upper)
        }
    }
}
