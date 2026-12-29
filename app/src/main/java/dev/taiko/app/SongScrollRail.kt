package dev.taiko.app

import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.widget.AbsListView
import android.widget.GridView
import kotlin.math.roundToInt

/** A sibling of the grid, so the drag target never covers a song tile. */
internal class SongScrollRail(private val grid:GridView):View(grid.context),AbsListView.OnScrollListener {
    private val density=resources.displayMetrics.density
    private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
    private var fraction=0f
    private var thumb=0f
    private var grab=0f
    private var travelRows=0f
    private var dragging=false
    private val columns get()=grid.numColumns.coerceAtLeast(1)

    init {
        grid.setOnScrollListener(this)
        contentDescription=ui("快速滚动曲库","Scroll songs")
    }

    override fun onScrollStateChanged(view:AbsListView,state:Int) {}
    override fun onScroll(view:AbsListView,first:Int,visible:Int,total:Int){
        val tile=grid.getChildAt(0)
        val pitch=(tile?.height?:0)+grid.verticalSpacing
        val rows=(total+columns-1)/columns
        val viewport=grid.height+grid.verticalSpacing
        if(tile==null || pitch<=0 || viewport<=0 || rows*pitch<=viewport){
            thumb=0f
            dragging=false
        }else{
            travelRows=rows-viewport.toFloat()/pitch
            thumb=maxOf(32*density,height*viewport.toFloat()/(rows*pitch)).coerceAtMost(height*.9f)
            if(!dragging)fraction=((first/columns-tile.top.toFloat()/pitch)/travelRows).coerceIn(0f,1f)
        }
        invalidate()
    }

    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        onScroll(grid,grid.firstVisiblePosition,grid.childCount,grid.count)
    }

    override fun onDraw(canvas:Canvas){
        if(thumb<=0f)return
        val x=width*.5f
        val y=(height-thumb)*fraction
        ink.color=0x40241a45
        canvas.drawRoundRect(x-density,0f,x+density,height.toFloat(),density,density,ink)
        val r=density*if(dragging)4f else 2.5f
        ink.color=if(dragging)honey else 0xeaffffff.toInt()
        canvas.drawRoundRect(x-r,y,x+r,y+thumb,r,r,ink)
    }

    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(thumb<=0f)return false
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{
                dragging=true
                val offset=event.y-(height-thumb)*fraction
                grab=if(offset in 0f..thumb)offset else thumb/2
                parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE->if(!dragging)return false
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
                dragging=false
                parent.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
            else->return true
        }
        fraction=((event.y-grab)/(height-thumb)).coerceIn(0f,1f)
        val row=travelRows*fraction
        val pitch=grid.getChildAt(0).height+grid.verticalSpacing
        grid.setSelectionFromTop(row.toInt()*columns,-((row-row.toInt())*pitch).roundToInt())
        invalidate()
        return true
    }
}
