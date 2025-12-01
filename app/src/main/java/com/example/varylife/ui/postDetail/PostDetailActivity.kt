package com.example.varylife.ui.postDetail

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import coil.load
import com.example.varylife.R
import com.example.varylife.models.Post
import java.text.SimpleDateFormat
import java.util.*

class PostDetailActivity : AppCompatActivity() {

    private lateinit var btnBack: ImageView
    private lateinit var avatar: ImageView
    private lateinit var nickname: TextView
    private lateinit var btnFollow: TextView
    private lateinit var viewPager: ViewPager2
    private lateinit var title: TextView
    private lateinit var content: TextView
    private lateinit var createTime: TextView

    private var isFollowed = false

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_post_detail)

        initView()
        loadData()
    }

    private fun initView() {
        btnBack = findViewById(R.id.btnBack)
        avatar = findViewById(R.id.avatar)
        nickname = findViewById(R.id.nickname)
        btnFollow = findViewById(R.id.btnFollow)
        viewPager = findViewById(R.id.viewPager)
        title = findViewById(R.id.title)
        content = findViewById(R.id.content)
        createTime = findViewById(R.id.createTime)

        btnBack.setOnClickListener { finish() }

        btnFollow.setOnClickListener {
            isFollowed = !isFollowed
            updateFollowUI()
        }
    }

    private fun updateFollowUI() {
        if (isFollowed) {
            btnFollow.text = "已关注"
            btnFollow.setTextColor(getColor(R.color.grey))
        } else {
            btnFollow.text = "关注"
            btnFollow.setTextColor(getColor(R.color.red))
        }
    }

    private fun loadData() {
        val post = intent.getSerializableExtra("post") as? Post ?: return

        avatar.load(post.author.avatar)
        nickname.text = post.author.nickname
        title.text = post.title
        content.text = buildContentWithHashtags(post)
        createTime.text = formatTime(post.create_time)

        viewPager.adapter = PostDetailAdapter(post.clips)
    }

    private fun buildContentWithHashtags(post: Post): String {
        var str = post.content
        post.hashtag.forEach { tag ->
            if (tag.start >= 0 && tag.end <= str.length) {
                val word = str.substring(tag.start, tag.end)
                str = str.replace(word, "#$word")
            }
        }
        return str
    }

    private fun formatTime(timeMillis: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timeMillis

        val oneHour = 3600 * 1000
        val oneDay = 24 * oneHour

        return when {
            diff < oneDay -> {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMillis))
            }
            diff < 2 * oneDay -> {
                "昨天 " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMillis))
            }
            diff < 7 * oneDay -> {
                "${diff / oneDay} 天前"
            }
            else -> {
                SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(timeMillis))
            }
        }
    }
}
