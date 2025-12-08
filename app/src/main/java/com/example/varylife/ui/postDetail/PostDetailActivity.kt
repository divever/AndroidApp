package com.example.varylife.ui.community

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.viewpager2.widget.ViewPager2
import android.graphics.Color
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import coil.load
import com.bumptech.glide.Glide
import com.example.varylife.R
import com.example.varylife.models.Post
import java.text.SimpleDateFormat
import java.util.*
import android.util.Log

class PostDetailActivity : AppCompatActivity() {

    // 评论数据类
    data class Comment(val nickname: String, val content: String)

    private val commentList = mutableListOf<Comment>()
    private lateinit var commentListContainer: LinearLayout
    private lateinit var commentCountText: TextView

    // 进度条相关
    private lateinit var progressBarContainer: LinearLayout
    private lateinit var progressBarOverlay: View // 滚动变亮覆盖层
    private lateinit var viewPager: ViewPager2
    private var clips: List<com.example.varylife.models.Clip> = emptyList()
    private val progressSegments = mutableListOf<View>()
    private var currentPage = 0
    private var handler: Handler? = null
    private var imageSwitchRunnable: Runnable? = null
    private var progressAnimation: android.animation.ValueAnimator? = null
    private var isActivityPaused = false
    
    // 音乐相关
    private lateinit var btnMusic: ImageView
    private var isMusicPlaying = true // 初始为播放状态
    private var isManualScroll = false // 标记是否是手动滑动
    
    // 转场动画相关
    private var startX = -1
    private var startY = -1
    private var startWidth = -1
    private var startHeight = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_post_detail)

        val post = intent.getSerializableExtra("post_data") as? Post ?: return
        
        // 获取卡片起始位置信息
        startX = intent.getIntExtra("start_x", -1)
        startY = intent.getIntExtra("start_y", -1)
        startWidth = intent.getIntExtra("start_width", -1)
        startHeight = intent.getIntExtra("start_height", -1)
        
        // 如果有位置信息，设置自定义转场动画
        if (startX >= 0 && startY >= 0 && startWidth > 0 && startHeight > 0) {
            setupCustomTransition()
        } else {
            // 没有位置信息时使用默认动画
            overridePendingTransition(R.anim.scale_in, android.R.anim.fade_out)
        }

        // ViewPager2
        viewPager = findViewById(R.id.viewPager)
        progressBarContainer = findViewById(R.id.progressBarContainer)
        progressBarOverlay = findViewById(R.id.progressBarOverlay)
        
        if (!post.clips.isNullOrEmpty()) {
            clips = post.clips
            val adapter = PostMediaPagerAdapter(clips) { position ->
                // 视频播放完成回调
                onVideoCompleted(viewPager, clips.size)
            }
            viewPager.adapter = adapter
            
            // 初始化进度条
            if (clips.size > 1) {
                initProgressBar(clips.size)
                findViewById<View>(R.id.progressBarWrapper).visibility = View.VISIBLE
            } else {
                findViewById<View>(R.id.progressBarWrapper).visibility = View.GONE
            }
            
            // 设置页面变化监听
            viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageScrollStateChanged(state: Int) {
                    super.onPageScrollStateChanged(state)
                    // 检测手动滑动
                    when (state) {
                        ViewPager2.SCROLL_STATE_DRAGGING -> {
                            // 开始拖拽，标记为手动滑动
                            isManualScroll = true
                            // 停止自动切换
                            stopAutoSwitch()
                            stopProgressAnimation()
                        }
                        ViewPager2.SCROLL_STATE_IDLE -> {
                            // 滑动结束
                            if (isManualScroll) {
                                // 如果是手动切换，将音乐图标切换为off
                                if (isMusicPlaying) {
                                    isMusicPlaying = false
                                    btnMusic.setImageResource(R.drawable.ic_music_off)
                                    // 更新进度条为完全变亮
                                    if (clips.size > 1) {
                                        updateProgressBarFullBright(currentPage)
                                    }
                                }
                                isManualScroll = false
                            }
                        }
                    }
                }

                override fun onPageSelected(position: Int) {
                    currentPage = position
                    updateProgressBar(position)
                    // 只有在非手动切换且音乐开启时才启动自动切换
                    if (!isManualScroll && isMusicPlaying) {
                        startAutoSwitch(viewPager, clips, position)
                    } else if (isManualScroll) {
                        // 手动切换时，更新进度条为完全变亮
                        if (clips.size > 1) {
                            updateProgressBarFullBright(position)
                        }
                    }
                }
            })
            
            // 减慢切换动画速度 - 使用自定义 PageTransformer
            viewPager.setPageTransformer { page, position ->
                // 减慢切换动画，通过调整透明度变化
                val absPosition = Math.abs(position)
                if (absPosition >= 1) {
                    page.alpha = 0f
                } else {
                    page.alpha = 1 - absPosition * 0.5f // 减慢透明度变化
                }
            }
            
            // 通过反射调整 RecyclerView 的滑动速度
            try {
                val recyclerViewField = ViewPager2::class.java.getDeclaredField("mRecyclerView")
                recyclerViewField.isAccessible = true
                val recyclerView = recyclerViewField.get(viewPager) as androidx.recyclerview.widget.RecyclerView
                
                // 设置自定义的滑动速度
                val layoutManager = recyclerView.layoutManager as? androidx.recyclerview.widget.LinearLayoutManager
                if (layoutManager != null) {
                    // 通过反射调整滑动速度
                    val smoothScrollerField = androidx.recyclerview.widget.LinearLayoutManager::class.java.getDeclaredField("mSmoothScroller")
                    smoothScrollerField.isAccessible = true
                    val smoothScroller = smoothScrollerField.get(layoutManager)
                    
                    if (smoothScroller != null) {
                        try {
                            val millisPerInchField = smoothScroller.javaClass.getDeclaredField("mMillisPerInch")
                            millisPerInchField.isAccessible = true
                            millisPerInchField.setFloat(smoothScroller, 150f) // 默认是25f，增大这个值会减慢动画
                        } catch (e: NoSuchFieldException) {
                            // 某些版本可能没有这个字段，忽略
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("PostDetail", "Failed to slow down ViewPager2 animation", e)
            }
            
            // 初始化自动切换
            handler = Handler(Looper.getMainLooper())
            startAutoSwitch(viewPager, clips, 0)
        }

        // 标题
        val txtTitle: TextView = findViewById(R.id.title)
        txtTitle.text = post.title

        // 作者昵称
        val txtAuthor: TextView = findViewById(R.id.nickname)
        txtAuthor.text = post.author.nickname

        // 关注按钮
        val btnFollow: TextView = findViewById(R.id.btnFollow)
        val followPrefs = getSharedPreferences("follow_state", Context.MODE_PRIVATE)
        val followKey = "follow_${post.author.user_id}"
        var isFollowed = followPrefs.getBoolean(followKey, false)
        updateFollowUI(btnFollow, isFollowed)

        btnFollow.setOnClickListener {
            isFollowed = !isFollowed
            updateFollowUI(btnFollow, isFollowed)
            followPrefs.edit().putBoolean(followKey, isFollowed).apply()
        }

        // 头像
        val avatar: ImageView = findViewById(R.id.avatar)
        Glide.with(avatar.context)
            .load(post.author.avatar)
            .placeholder(R.color.grey)
            .error(R.color.red)
            .circleCrop()
            .into(avatar)

        // 正文和标签处理
        val txtcontent: TextView = findViewById(R.id.content)
        val txtTag: TextView = findViewById(R.id.tag)
        Log.d("TAG", "onCreate: ${post.content}, tags: ${post.hashtag}")

        // 处理标签：从 content 中提取标签并移除标签内容
        // 处理 null 情况：如果 hashtag 为 null，使用空列表
        val hashtags = post.hashtag ?: emptyList()
        val content = post.content ?: ""
        val (processedContent, tags) = extractTagsAndRemoveFromContent(content, hashtags)
        txtcontent.text = processedContent
        
        // 显示标签：如果 tags 为空或 null，隐藏标签视图
        if (tags.isNotEmpty()) {
            txtTag.visibility = View.VISIBLE
            txtTag.text = tags.joinToString(" ") { "#$it" }
            // 设置标签可点击
            txtTag.setOnTouchListener { view, event ->
                if (event.action == android.view.MotionEvent.ACTION_UP) {
                    val textView = view as TextView
                    val layout = textView.layout
                    if (layout != null) {
                        val x = event.x.toInt() + textView.scrollX
                        val y = event.y.toInt() + textView.scrollY
                        val line = layout.getLineForVertical(y)
                        val offset = layout.getOffsetForHorizontal(line, x.toFloat())
                        
                        // 根据点击位置找到对应的tag
                        val clickedTag = getClickedTag(tags, textView.text.toString(), offset)
                        if (clickedTag.isNotEmpty()) {
                            // 跳转到搜索结果页
                            val intent = Intent(this, com.example.varylife.ui.tagSearch.TagSearchActivity::class.java)
                            intent.putExtra("search_tag", clickedTag)
                            startActivity(intent)
                            return@setOnTouchListener true
                        }
                    }
                }
                false
            }
        } else {
            txtTag.visibility = View.GONE
        }

        // 创建时间
        val txtCreateTime: TextView = findViewById(R.id.createTime)
        txtCreateTime.text = formatTime(post.create_time)

        // 评论区域初始化
        commentListContainer = findViewById(R.id.commentList)
        commentCountText = findViewById(R.id.commentCount)
        initializeComments(post.post_id)

        // 点赞按钮和点赞数
        val btnLike: ImageView = findViewById(R.id.btnLike)
        val txtLikeCount: TextView = findViewById(R.id.txtLikeCount)
        
        // ---- Like Logic ----
        val prefs = getSharedPreferences("post_likes", Context.MODE_PRIVATE)
        val likeStateKey = "like_state_${post.post_id}"
        val likeCountKey = "like_count_${post.post_id}"
        
        var isLiked = prefs.getBoolean(likeStateKey, false)
        // 如果 SharedPreferences 中没有保存的值，生成1~500的随机数
        var currentCount = if (prefs.contains(likeCountKey)) {
            prefs.getInt(likeCountKey, 0)
        } else {
            val randomCount = Random().nextInt(500) + 1 // 1~500的随机数
            // 保存随机生成的点赞数
            prefs.edit().putInt(likeCountKey, randomCount).apply()
            randomCount
        }
        
        txtLikeCount.text = currentCount.toString()
        btnLike.setImageDrawable(ContextCompat.getDrawable(this,
            if (isLiked) R.drawable.ic_like_on else R.drawable.ic_like_off))
        
        btnLike.setOnClickListener {
            if (isLiked) {
                isLiked = false
                currentCount--
                btnLike.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.ic_like_off))
            } else {
                isLiked = true
                currentCount++
                btnLike.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.ic_like_on))
            }
            txtLikeCount.text = currentCount.toString()
            
            with(prefs.edit()) {
                putBoolean(likeStateKey, isLiked)
                putInt(likeCountKey, currentCount)
                apply()
            }
        }

        // 返回按钮
        val btnBack: ImageView = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            // 设置结果，通知列表页有更新
            setResult(RESULT_OK)
            finishWithCustomAnimation()
        }

        // 分享按钮
        val btnShare: ImageView = findViewById(R.id.btnShare)
        btnShare.setOnClickListener {
            showShareDialog(post)
        }

        // 评论输入框
        val quickComment: TextView = findViewById(R.id.quickComment)
        quickComment.setOnClickListener {
            showCommentInputDialog(post.post_id)
        }

        // 音乐图标
        btnMusic = findViewById(R.id.btnMusic)
        btnMusic.setOnClickListener {
            toggleMusic()
        }
    }

    // 重写返回键，确保返回时也设置结果
    override fun onBackPressed() {
        setResult(RESULT_OK)
        finishWithCustomAnimation()
    }
    
    /**
     * 使用自定义动画关闭 Activity
     */
    private fun finishWithCustomAnimation() {
        if (startX >= 0 && startY >= 0 && startWidth > 0 && startHeight > 0) {
            // 有位置信息，使用自定义缩小动画
            val rootView = findViewById<View>(android.R.id.content)
            val screenWidth = resources.displayMetrics.widthPixels
            val screenHeight = resources.displayMetrics.heightPixels
            
            // 计算缩放比例
            val scaleX = startWidth.toFloat() / screenWidth
            val scaleY = startHeight.toFloat() / screenHeight
            
            // 计算平移距离
            val finalCenterX = screenWidth / 2f
            val finalCenterY = screenHeight / 2f
            val startCenterX = startX + startWidth / 2f
            val startCenterY = startY + startHeight / 2f
            
            val translateX = startCenterX - finalCenterX
            val translateY = startCenterY - finalCenterY
            
            // 执行缩小动画
            rootView.animate()
                .scaleX(scaleX)
                .scaleY(scaleY)
                .translationX(translateX)
                .translationY(translateY)
                .alpha(0f)
                .setDuration(200)
                .setInterpolator(android.view.animation.AccelerateInterpolator())
                .withEndAction {
                    finish()
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                }
                .start()
        } else {
            // 没有位置信息，使用默认动画
            finish()
            overridePendingTransition(android.R.anim.fade_in, R.anim.scale_out)
        }
    }
    
    /**
     * 设置自定义转场动画（从卡片位置放大）
     */
    private fun setupCustomTransition() {
        val rootView = findViewById<View>(android.R.id.content)
        rootView.post {
            // 获取详情页的最终位置和大小
            val screenWidth = resources.displayMetrics.widthPixels
            val screenHeight = resources.displayMetrics.heightPixels
            
            // 计算缩放比例
            val scaleX = startWidth.toFloat() / screenWidth
            val scaleY = startHeight.toFloat() / screenHeight
            
            // 计算平移距离（使卡片中心对齐）
            val finalCenterX = screenWidth / 2f
            val finalCenterY = screenHeight / 2f
            val startCenterX = startX + startWidth / 2f
            val startCenterY = startY + startHeight / 2f
            
            val translateX = startCenterX - finalCenterX
            val translateY = startCenterY - finalCenterY
            
            // 设置初始状态
            rootView.scaleX = scaleX
            rootView.scaleY = scaleY
            rootView.translationX = translateX
            rootView.translationY = translateY
            rootView.alpha = 0f
            
            // 执行动画到最终状态
            rootView.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationX(0f)
                .translationY(0f)
                .alpha(1f)
                .setDuration(200)
                .setInterpolator(android.view.animation.DecelerateInterpolator())
                .start()
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityPaused = true
        stopAutoSwitch()
    }

    override fun onResume() {
        super.onResume()
        isActivityPaused = false
        if (::viewPager.isInitialized && clips.isNotEmpty() && clips.size > 1) {
            startAutoSwitch(viewPager, clips, currentPage)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAutoSwitch()
        handler = null
    }

    /**
     * 格式化时间戳
     * 规则：
     * - 24h内：显示 HH:mm 或 "昨天 HH:mm"
     * - 7天内：显示 "x天前"
     * - 其余：显示 MM-dd
     */
    private fun formatTime(timestamp: Long): String {
        val now = Calendar.getInstance()
        val createTime = Calendar.getInstance().apply {
            // 判断时间戳是秒级还是毫秒级（通常秒级时间戳小于 10^12）
            timeInMillis = if (timestamp < 1_000_000_000_000L) {
                timestamp * 1000 // 秒级时间戳
            } else {
                timestamp // 毫秒级时间戳
            }
        }

        val diffMillis = now.timeInMillis - createTime.timeInMillis
        val diffHours = diffMillis / (60 * 60 * 1000)
        val diffDays = (diffMillis / (24 * 60 * 60 * 1000)).toInt()

        // 判断是否是今天
        val isToday = now.get(Calendar.DAY_OF_YEAR) == createTime.get(Calendar.DAY_OF_YEAR) &&
                now.get(Calendar.YEAR) == createTime.get(Calendar.YEAR)
        
        // 判断是否是昨天
        val yesterday = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = yesterday.get(Calendar.DAY_OF_YEAR) == createTime.get(Calendar.DAY_OF_YEAR) &&
                yesterday.get(Calendar.YEAR) == createTime.get(Calendar.YEAR)

        return when {
            // 24小时内
            diffHours < 24 -> {
                when {
                    isToday -> {
                        // 今天，显示 HH:mm
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(createTime.time)
                    }
                    isYesterday -> {
                        // 昨天，显示 "昨天 HH:mm"
                        "昨天 ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(createTime.time)}"
                    }
                    else -> {
                        // 其他情况（理论上不应该发生，但保险起见）
                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(createTime.time)
                    }
                }
            }
            // 7天内
            diffDays in 1..6 -> {
                "${diffDays}天前"
            }
            // 其余显示 MM-dd
            else -> {
                SimpleDateFormat("MM-dd", Locale.getDefault()).format(createTime.time)
            }
        }
    }

    /**
     * 从内容中提取标签并移除标签文本
     * start 是闭区间，end 是开区间
     * 支持多个标签，按在内容中的出现顺序（start位置）排序
     * @return Pair<处理后的内容, 标签列表（按出现顺序）>
     */
    private fun extractTagsAndRemoveFromContent(content: String, hashtags: List<com.example.varylife.models.Hashtag>?): Pair<String, List<String>> {
        // 处理 null 或空列表的情况
        if (hashtags.isNullOrEmpty()) {
            return Pair(content, emptyList())
        }

        // 过滤并验证有效的标签位置
        val validTags = hashtags.filter { tag ->
            tag.start >= 0 && tag.end > tag.start && tag.end <= content.length && tag.start < content.length
        }

        if (validTags.isEmpty()) {
            return Pair(content, emptyList())
        }

        // 按 start 位置升序排序，保持标签在内容中的出现顺序
        val sortedTagsByStart = validTags.sortedBy { it.start }
        
        // 提取标签文本（按出现顺序）
        // 注意：start 位置是 #，所以标签文本从 start+1 开始
        val tagTexts = sortedTagsByStart.map { tag ->
            if (tag.start + 1 < tag.end) {
                content.substring(tag.start + 1, tag.end)
            } else {
                "" // 如果标签只有 #，返回空字符串
            }
        }.filter { it.isNotEmpty() }

        // 按 start 位置降序排序，从后往前移除，避免索引变化
        val sortedTagsByStartDesc = validTags.sortedByDescending { it.start }

        // 从内容中移除标签文本（从后往前移除，避免索引变化）
        var processedContent = content
        sortedTagsByStartDesc.forEach { tag ->
            if (tag.start < processedContent.length && tag.end <= processedContent.length) {
                processedContent = processedContent.removeRange(tag.start, tag.end)
            }
        }

        return Pair(processedContent, tagTexts)
    }

    /**
     * 根据关注状态更新 UI
     */
    private fun updateFollowUI(btnFollow: TextView, isFollowed: Boolean) {
        if (isFollowed) {
            btnFollow.text = "已关注"
            btnFollow.setTextColor(Color.parseColor("#888888"))
            btnFollow.background = ContextCompat.getDrawable(this, R.drawable.bg_follow_followed)
        } else {
            btnFollow.text = "关注"
            btnFollow.setTextColor(Color.parseColor("#FF3B30"))
            btnFollow.background = ContextCompat.getDrawable(this, R.drawable.bg_follow_unfollow)
        }
    }

    /**
     * 显示分享对话框
     */
    private fun showShareDialog(post: Post) {
        // 构造详情页 URL（根据实际需求调整 URL 格式）
        val url = "https://varylife.com/post/${post.post_id}"
        
        // 创建对话框内容视图
        val titleView = TextView(this).apply {
            text = "是否复制分析链接"
            textSize = 18f
            setPadding(
                (32 * resources.displayMetrics.density).toInt(),
                (24 * resources.displayMetrics.density).toInt(),
                (32 * resources.displayMetrics.density).toInt(),
                (8 * resources.displayMetrics.density).toInt()
            )
        }
        val urlView = TextView(this).apply {
            text = url
            textSize = 14f
            setTextColor(Color.parseColor("#666666"))
            setPadding(
                (32 * resources.displayMetrics.density).toInt(),
                (8 * resources.displayMetrics.density).toInt(),
                (32 * resources.displayMetrics.density).toInt(),
                (24 * resources.displayMetrics.density).toInt()
            )
        }
        
        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(titleView)
            addView(urlView)
        }
        
        // 创建对话框
        val dialog = AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("确定") { d, _ ->
                // 复制 URL 到剪贴板
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("分享链接", url)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, "链接已复制", Toast.LENGTH_SHORT).show()
                // 仅关闭对话框，保留在详情页
                d.dismiss()
            }
            .setNegativeButton("取消") { d, _ ->
                // 仅关闭对话框
                d.dismiss()
            }
            .create()
        
        dialog.show()
        
        // 设置按钮颜色和位置
        val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val negativeButton = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
        
        positiveButton?.setTextColor(Color.parseColor("#FF3B30"))
        negativeButton?.setTextColor(Color.parseColor("#888888"))
    }

    /**
     * 初始化评论（1-3条随机评论）
     */
    private fun initializeComments(postId: String) {
        val commentPrefs = getSharedPreferences("post_comments", Context.MODE_PRIVATE)
        val commentKey = "comments_$postId"
        val savedComments = commentPrefs.getStringSet(commentKey, null)

        if (savedComments != null && savedComments.isNotEmpty()) {
            // 从保存的评论中恢复
            commentList.clear()
            savedComments.forEach { commentStr ->
                val parts = commentStr.split("|||")
                if (parts.size == 2) {
                    commentList.add(Comment(parts[0], parts[1]))
                }
            }
        } else {
            // 生成随机评论（1-3条）
            val random = Random()
            val commentCount = random.nextInt(3) + 1 // 1-3条
            val nicknames = (1..10).map { "用户$it" }
            val contents = listOf(
                "真不错呢！",
                "羡慕。。。",
                "希望我也可以取看看",
                "这个世界真大！",
                "这是哪里？"
            )

            commentList.clear()
            repeat(commentCount) {
                val nickname = nicknames[random.nextInt(nicknames.size)]
                val content = contents[random.nextInt(contents.size)]
                commentList.add(Comment(nickname, content))
            }

            // 保存评论
            saveComments(postId)
        }

        updateCommentUI()
    }

    /**
     * 保存评论到 SharedPreferences
     */
    private fun saveComments(postId: String) {
        val commentPrefs = getSharedPreferences("post_comments", Context.MODE_PRIVATE)
        val commentKey = "comments_$postId"
        val commentSet = commentList.map { "${it.nickname}|||${it.content}" }.toSet()
        commentPrefs.edit().putStringSet(commentKey, commentSet).apply()
    }

    /**
     * 更新评论 UI
     */
    private fun updateCommentUI() {
        // 更新评论数量
        commentCountText.text = "共${commentList.size}条评论"

        // 清空并重新添加评论视图
        commentListContainer.removeAllViews()

        commentList.forEach { comment ->
            val commentView = createCommentView(comment)
            commentListContainer.addView(commentView)
        }
    }

    /**
     * 创建单个评论视图
     */
    private fun createCommentView(comment: Comment): View {
        val commentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, (12 * resources.displayMetrics.density).toInt())
            }
        }

        val nicknameView = TextView(this).apply {
            text = comment.nickname
            textSize = 14f
            setTextColor(Color.parseColor("#333333"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val contentView = TextView(this).apply {
            text = comment.content
            textSize = 14f
            setTextColor(Color.parseColor("#666666"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, (4 * resources.displayMetrics.density).toInt(), 0, 0)
            }
        }

        commentLayout.addView(nicknameView)
        commentLayout.addView(contentView)

        return commentLayout
    }

    /**
     * 显示评论输入对话框
     */
    private fun showCommentInputDialog(postId: String) {
        val inputEditText = EditText(this).apply {
            hint = "好想说点什么..."
            textSize = 14f
            setPadding(
                (16 * resources.displayMetrics.density).toInt(),
                (12 * resources.displayMetrics.density).toInt(),
                (16 * resources.displayMetrics.density).toInt(),
                (12 * resources.displayMetrics.density).toInt()
            )
        }

        val dialog = AlertDialog.Builder(this)
            .setView(inputEditText)
            .setPositiveButton("发布") { d, _ ->
                val content = inputEditText.text.toString().trim()
                if (content.isNotEmpty()) {
                    // 添加评论
                    commentList.add(Comment("me", content))
                    saveComments(postId)
                    updateCommentUI()
                }
                d.dismiss()
            }
            .setNegativeButton("取消") { d, _ ->
                d.dismiss()
            }
            .create()

        dialog.show()

        // 设置按钮颜色
        val positiveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val negativeButton = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)

        positiveButton?.setTextColor(Color.parseColor("#FF3B30"))
        negativeButton?.setTextColor(Color.parseColor("#888888"))

        // 初始时禁用发布按钮（如果内容为空）
        positiveButton?.isEnabled = false
        inputEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                positiveButton?.isEnabled = s?.toString()?.trim()?.isNotEmpty() ?: false
            }
        })
    }

    /**
     * 初始化进度条
     */
    private fun initProgressBar(clipCount: Int) {
        progressBarContainer.removeAllViews()
        progressSegments.clear()

        val segmentHeight = (3 * resources.displayMetrics.density).toInt()
        val segmentMargin = (4 * resources.displayMetrics.density).toInt()
        
        // 计算每个段位的宽度，让进度条接近屏幕左右边缘
        val screenWidth = resources.displayMetrics.widthPixels
        val padding = (16 * resources.displayMetrics.density).toInt() * 2 // 左右padding
        val totalMargin = segmentMargin * (clipCount - 1) // 所有段位之间的间距
        val availableWidth = screenWidth - padding - totalMargin
        val segmentWidth = availableWidth / clipCount

        repeat(clipCount) { index ->
            val segment = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(segmentWidth, segmentHeight).apply {
                    if (index < clipCount - 1) {
                        setMargins(0, 0, segmentMargin, 0)
                    }
                }
                background = ContextCompat.getDrawable(
                    this@PostDetailActivity,
                    if (index == 0) R.drawable.progress_segment_active else R.drawable.progress_segment_inactive
                )
            }
            progressBarContainer.addView(segment)
            progressSegments.add(segment)
        }
    }

    /**
     * 更新进度条
     */
    private fun updateProgressBar(activeIndex: Int) {
        // 重置所有段位为灰色
        progressSegments.forEach { segment ->
            segment.background = ContextCompat.getDrawable(
                this,
                R.drawable.progress_segment_inactive
            )
        }
        
        // 隐藏覆盖层
        progressBarOverlay.visibility = View.GONE
        stopProgressAnimation()
    }

    /**
     * 开始自动切换
     */
    private fun startAutoSwitch(viewPager: ViewPager2, clips: List<com.example.varylife.models.Clip>, position: Int) {
        stopAutoSwitch()
        stopProgressAnimation()

        if (isActivityPaused || clips.isEmpty()) return

        // 如果音乐关闭，停止自动切换，让当前进度条整个变亮
        if (!isMusicPlaying) {
            updateProgressBarFullBright(position)
            return
        }

        val clip = clips[position]
        if (clip.type == 0) {
            // 图片：启动滚动变亮动画，3秒后切换
            startProgressAnimation(position, clips.size)
            imageSwitchRunnable = Runnable {
                if (!isActivityPaused && isMusicPlaying) {
                    switchToNext(viewPager, clips.size)
                }
            }
            handler?.postDelayed(imageSwitchRunnable!!, 3000)
        } else {
            // 视频：不显示滚动动画，直接显示当前段位为白色
            updateProgressBarForVideo(position)
        }
        // 视频：通过 PostMediaPagerAdapter 的回调处理
    }

    /**
     * 停止自动切换
     */
    private fun stopAutoSwitch() {
        imageSwitchRunnable?.let {
            handler?.removeCallbacks(it)
            imageSwitchRunnable = null
        }
    }

    /**
     * 停止进度条动画
     */
    private fun stopProgressAnimation() {
        progressAnimation?.cancel()
        progressAnimation = null
    }

    /**
     * 启动滚动变亮动画（图片）
     */
    private fun startProgressAnimation(currentIndex: Int, totalCount: Int) {
        if (progressSegments.isEmpty() || currentIndex >= progressSegments.size) return

        // 等待布局完成后再计算位置
        progressBarContainer.post {
            val currentSegment = progressSegments[currentIndex]
            val wrapper = findViewById<android.widget.FrameLayout>(R.id.progressBarWrapper)
            
            // 使用 getLeft() 和 getTop() 获取相对于父容器的位置
            // 段位相对于 progressBarContainer 的位置
            val segmentLeft = currentSegment.left
            val segmentTop = currentSegment.top
            
            // progressBarContainer 相对于 wrapper 的位置
            val containerLeft = progressBarContainer.left
            val containerTop = progressBarContainer.top
            
            // wrapper 的 paddingStart
            val wrapperPaddingStart = wrapper.paddingStart
            
            // 计算相对于wrapper的精确位置（减去wrapper的padding，因为覆盖层在wrapper内部）
            val relativeX = containerLeft + segmentLeft - wrapperPaddingStart
            val relativeY = containerTop + segmentTop
            
            val segmentWidth = currentSegment.width
            val segmentHeight = currentSegment.height
            
            // 设置覆盖层初始位置和大小（精确对齐到段位）
            val overlayParams = android.widget.FrameLayout.LayoutParams(
                0,
                segmentHeight
            )
            overlayParams.leftMargin = relativeX
            overlayParams.topMargin = relativeY
            progressBarOverlay.layoutParams = overlayParams
            progressBarOverlay.visibility = View.VISIBLE
            
            // 创建动画：从0宽度到段位宽度
            progressAnimation = android.animation.ValueAnimator.ofInt(0, segmentWidth).apply {
                duration = 3000 // 3秒
                addUpdateListener { animator ->
                    val width = animator.animatedValue as Int
                    val params = progressBarOverlay.layoutParams as android.widget.FrameLayout.LayoutParams
                    params.width = width
                    progressBarOverlay.layoutParams = params
                }
                start()
            }
        }
    }

    /**
     * 更新进度条（视频）
     */
    private fun updateProgressBarForVideo(activeIndex: Int) {
        progressSegments.forEachIndexed { index, segment ->
            segment.background = ContextCompat.getDrawable(
                this,
                if (index == activeIndex) R.drawable.progress_segment_active else R.drawable.progress_segment_inactive
            )
        }
    }

    /**
     * 切换到下一个
     */
    private fun switchToNext(viewPager: ViewPager2, clipCount: Int) {
        val nextPage = if (currentPage < clipCount - 1) {
            currentPage + 1
        } else {
            0 // 回到第一个
        }
        viewPager.setCurrentItem(nextPage, true)
    }

    /**
     * 视频播放完成回调
     */
    private fun onVideoCompleted(viewPager: ViewPager2, clipCount: Int) {
        // 如果音乐正在播放，继续切换
        if (!isActivityPaused && isMusicPlaying) {
            switchToNext(viewPager, clipCount)
        }
    }

    /**
     * 切换音乐播放状态
     */
    private fun toggleMusic() {
        isMusicPlaying = !isMusicPlaying

        if (isMusicPlaying) {
            // 开始播放：恢复图标，恢复自动切换
            btnMusic.setImageResource(R.drawable.ic_music_on)
            if (clips.isNotEmpty() && clips.size > 1) {
                startAutoSwitch(viewPager, clips, currentPage)
            }
        } else {
            // 停止播放：切换图标，停止自动切换，让当前进度条整个变亮
            btnMusic.setImageResource(R.drawable.ic_music_off)
            stopAutoSwitch()
            stopProgressAnimation()
            if (clips.isNotEmpty() && clips.size > 1) {
                updateProgressBarFullBright(currentPage)
            }
        }
    }

    /**
     * 更新进度条为完全变亮（音乐关闭时）
     */
    private fun updateProgressBarFullBright(activeIndex: Int) {
        // 隐藏覆盖层
        progressBarOverlay.visibility = View.GONE

        // 将所有段位设为灰色
        progressSegments.forEach { segment ->
            segment.background = ContextCompat.getDrawable(
                this,
                R.drawable.progress_segment_inactive
            )
        }

        // 将当前段位设为白色
        if (activeIndex < progressSegments.size) {
            progressSegments[activeIndex].background = ContextCompat.getDrawable(
                this,
                R.drawable.progress_segment_active
            )
        }
    }

    /**
     * 获取点击的tag文本
     */
    private fun getClickedTag(tags: List<String>, tagText: String, offset: Int): String {
        // 根据点击的文本位置找到对应的tag
        var currentPos = 0
        for (tag in tags) {
            val tagWithHash = "#$tag"
            val tagStart = tagText.indexOf(tagWithHash, currentPos)
            if (tagStart != -1) {
                val tagEnd = tagStart + tagWithHash.length
                // 如果点击位置在这个tag的范围内
                if (offset >= tagStart && offset <= tagEnd) {
                    return tag
                }
                currentPos = tagEnd + 1 // +1 跳过空格
            }
        }
        // 如果无法确定，返回第一个tag
        return tags.firstOrNull() ?: ""
    }
}
