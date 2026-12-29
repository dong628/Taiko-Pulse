package dev.taiko.app

class MedalCount {
    var total=0
        private set
    var clear=0
        private set
    var fc=0
        private set
    var ap=0
        private set
    fun add(tier:Int){
        total++
        if(tier>=1)clear++
        if(tier>=2)fc++
        if(tier>=3)ap++
    }
}

class PlayerStats {
    val total=MedalCount()
    val byCourse=courses.associateWith{MedalCount()}
    val byLevel=mutableMapOf<Difficulty,MedalCount>()
    fun add(d:Difficulty,tier:Int){
        val group=byCourse[d.course]?:return
        total.add(tier)
        group.add(tier)
        byLevel.getOrPut(d){MedalCount()}.add(tier)
    }
}
