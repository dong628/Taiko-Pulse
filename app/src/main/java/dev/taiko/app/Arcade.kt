package dev.taiko.app

import kotlin.math.*

/** Approximate AC16 distribution for user charts without cabinet-specific tables. */
class Arcade(chart:Chart,goal:Int?=null){
    private val course=when(chart.name.trim().lowercase()){
        "easy","0","かんたん"->0
        "normal","1","ふつう"->1
        "hard","2","むずかしい"->2
        else->3
    }
    private val stars=chart.level.toDoubleOrNull()?.toInt()?:5
    private val count=chart.notes.count{it.type in 1..4}
    val clearAt=goal?:listOf(60,70,70,80)[course]
    private val fullRatio=when(course){
        0->when{stars<=1->.60;stars<=3->.63333;else->.73333}
        1->when{stars<=2->.656;stars==3->.695;stars==4->.703;else->.75}
        2->when{stars<=2->.776;stars==3->.725;stars==4->.691;stars==5->.675;else->.687}
        else->when{stars<=7->.7075;stars==8->.70;else->.77}
    }
    private val penalty=when(course){
        0->.5
        1->when{stars<=3->.5;stars==4->.75;else->1.0}
        2->when{stars<=2->.75;stars==3->1.0;stars==4->1.17;else->1.25}
        else->if(stars<8)1.6 else 2.0
    }
    private val step=100.0/(count.coerceAtLeast(1)*fullRatio)
    private val reserve=chart.notes.sumOf{
        when(it.type){
            5,6->max(0.0,it.end-it.time)/60.0
            7,9->max(0,it.target).toDouble()
            else->0.0
        }
    }.coerceAtMost(9999.0).roundToInt()
    val unit=if(count==0)0 else max(10,ceil((1000000-100*reserve)/(count*10.0)).toInt()*10)
    var soul=0.0
        private set
    val percent get()=floor(soul+1e-8).toInt()
    val cleared get()=percent>=clearAt
    fun reset(){soul=0.0}
    fun hit(perfect:Boolean):Int{
        soul=min(100.0,soul+step*(if(perfect)1.0 else if(course==3).5 else .75))
        return if(perfect)unit else unit/20*10
    }
    fun miss(){soul=max(0.0,soul-step*penalty)}
}
