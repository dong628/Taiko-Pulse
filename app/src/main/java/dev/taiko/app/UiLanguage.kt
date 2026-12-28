package dev.taiko.app

// UI language only. Keep TJA course IDs, icon keys, search metadata and records stable.
@Volatile internal var english=false

internal fun ui(zh:String,en:String)=if(english)en else zh

internal fun courseLabel(course:String)=if(!english)course else when(course){
    "简"->"Easy"
    "普"->"Normal"
    "难"->"Hard"
    "鬼"->"Oni"
    "裏"->"Ura"
    else->course
}

internal fun iconLabel(key:String)=if(!english)key else when(key){
    "随机选曲"->"Random song"
    "设置"->"Settings"
    "导入"->"Import"
    "刷新"->"Refresh"
    "返回"->"Back"
    "循环"->"Loop"
    "收藏"->"Favorite"
    "已收藏"->"Favorited"
    "小音符"->"Small"
    "自动"->"Auto"
    "翻转"->"Swap"
    "随机"->"Random"
    "自动连打"->"Auto roll"
    "同速"->"Constant"
    else->key
}
