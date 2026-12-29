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
    "流速"->"Scroll"
    "曲速"->"Rate"
    "严判"->"Strict"
    "自动重开"->"Retry"
    "自动结束"->"End"
    "继续游戏"->"Continue"
    "可血条"->"OK HP"
    "不可血条"->"Miss HP"
    "同速"->"Constant"
    else->key
}

internal fun fullCourse(course:String)=if(english)courseLabel(course) else when(course){
    "简"->"简单"
    "普"->"普通"
    "难"->"困难"
    "鬼"->"魔王"
    "裏"->"里魔王"
    else->course
}
