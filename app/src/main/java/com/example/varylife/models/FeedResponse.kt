package com.example.varylife.models
import java.io.Serializable
// 根对象
data class FeedResponse(
    val status_code: Int,
    val has_more: Int,
    val post_list: List<Post>
): Serializable

// 单条作品
data class Post(
    val post_id: String,
    val title: String,
    val content: String,
    val hashtag: List<Hashtag>,
    val create_time: Long,
    val author: Author,
    val clips: List<Clip>,
    val music: Music?
): Serializable

// 话题标签
data class Hashtag(
    val start: Int,
    val end: Int
): Serializable

// 作者信息
data class Author(
    val user_id: String,
    val nickname: String,
    val avatar: String
): Serializable

// 图片/视频片段
data class Clip(
    val type: Int, // 0 图片, 1 视频
    val width: Int,
    val height: Int,
    val url: String
): Serializable

// 音乐信息
data class Music(
    val volume: Int,
    val seek_time: Int,
    val url: String
): Serializable
