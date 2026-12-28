package dev.taiko.app

import kotlin.math.*

/** Keep the preview, hand drill and music on the same arrangement and normal branch. */
class PracticeSheet(source:Chart){
    val chart=source.copy(branches=null,notes=source.notes.map{if(it.fork<0)it else it.copy(fork=-1)})
    val bars=chart.measures
    val rows=List(bars.size){mutableListOf<Note>()}
    var columns=4
    var top=0
    var first=0
        private set
    var last=bars.lastIndex
        private set
    var anchor:Int?=null
        private set
    init{
        // Index sustained notes on both sides of a bar break.
        for(n in chart.notes)if(n.type>0){
            var i=bars.binarySearch(n.time).let{if(it<0)-it-2 else it}.coerceAtLeast(0)
            while(i<bars.size && (bars[i]<n.end || bars[i]==n.time)){
                rows[i++].add(n)
            }
        }
    }
    fun end(i:Int)=bars.getOrNull(i+1)?:chart.duration
    var clip:LongRange?=null
        private set
    fun selectClip(span:LongRange):Boolean{
        if(span.last<=span.first || bars.isEmpty())return false
        val start=bars.indices.firstOrNull{end(it)>span.first}?:return false
        val stop=bars.indices.lastOrNull{bars[it]<span.last}?:return false
        if(start>stop || chart.notes.none{it.inClip(span)})return false
        clip=span;first=start;last=stop;anchor=null;top=start
        return true
    }
    private fun Note.inClip(span:LongRange)=type>0 && time<span.last && (time>=span.first || end>span.first)
    fun select(i:Int){
        clip=null
        val a=anchor
        first=min(i,a?:i);last=max(i,a?:i)
        anchor=if(a==null)i else null
    }
    fun reset(){clip=null;first=0;last=bars.lastIndex;anchor=null}
    fun range()=clip?:floor(bars[first]).toLong()..floor(end(last)).toLong()
    fun notes()=clip?.let{span->chart.notes.filter{it.inClip(span)}}?:chart.notes.filter{it.type>0 && it.time<end(last) && (it.time>=bars[first] || it.end>bars[first])}
}

class HandSequence(val notes:List<Note>){
    var cursor=0
        private set
    var round=1
        private set
    var mistakes=0
        private set
    init{require(notes.isNotEmpty())}
    // Freeze the gameplay lane at the current hit, ignoring uniform-speed MOD.
    fun distance(from:Int,to:Int,scroll:Double)=
        (notes[to].time-notes[from].time)*abs(notes[to].speed)*scroll
    fun restart(){cursor=0;round=1;mistakes=0}
    fun hit(red:Boolean):Boolean{
        val type=notes[cursor].type
        if(type!=5 && type!=6 && red!=(type%2==1)){mistakes++;return false}
        if(++cursor==notes.size){cursor=0;round++}
        return true
    }
}
