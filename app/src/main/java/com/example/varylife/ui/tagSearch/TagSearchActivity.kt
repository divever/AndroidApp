package com.example.varylife.ui.tagSearch

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import android.graphics.Rect
import com.example.varylife.R
import com.example.varylife.models.FeedResponse
import com.example.varylife.models.Post
import com.example.varylife.network.RetrofitClient
import com.example.varylife.ui.community.PostAdapter
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import android.util.Log

class TagSearchActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyText: TextView
    private lateinit var loadingLayout: LinearLayout
    private var adapter: PostAdapter? = null
    private val postList = mutableListOf<Post>()
    private var isLoading = false
    private var hasMore = true
    private val handler = Handler(Looper.getMainLooper())
    private var searchTag: String = ""

    // Activity Result Launcher 用于接收详情页返回的结果
    private lateinit var detailLauncher: androidx.activity.result.ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tag_search)

        // 获取搜索的tag
        searchTag = intent.getStringExtra("search_tag") ?: ""

        // 注册 Activity Result Launcher
        detailLauncher = registerForActivityResult(
            androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == RESULT_OK) {
                adapter?.notifyDataSetChanged()
            }
        }

        // 初始化视图
        initViews()

        // 设置标题
        val titleText: TextView = findViewById(R.id.title)
        titleText.text = "#$searchTag"

        // 加载数据
        loadFeed()
    }

    private fun initViews() {
        recyclerView = findViewById(R.id.recyclerSearch)
        emptyText = findViewById(R.id.emptyText)
        loadingLayout = findViewById(R.id.loadingLayout)

        // 返回按钮
        val btnBack: ImageView = findViewById(R.id.btnBack)
        btnBack.setOnClickListener {
            finish()
        }

        // 设置 RecyclerView
        val layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)
        layoutManager.gapStrategy = StaggeredGridLayoutManager.GAP_HANDLING_NONE
        recyclerView.layoutManager = layoutManager
        recyclerView.addItemDecoration(StaggeredGridItemDecoration(8, 12))

        // 添加滚动监听，实现加载更多
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)

                if (dy > 0) {
                    val visibleItemCount = layoutManager.childCount
                    val totalItemCount = layoutManager.itemCount
                    val firstVisibleItemPositions = layoutManager.findFirstVisibleItemPositions(null)
                    val firstVisibleItemPosition = firstVisibleItemPositions.minOrNull() ?: 0

                    if (!isLoading && hasMore &&
                        (firstVisibleItemPosition + visibleItemCount) >= totalItemCount - 3) {
                        loadMoreFeed()
                    }
                }
            }
        })
    }

    private fun loadFeed() {
        if (isLoading) return
        isLoading = true
        loadingLayout.visibility = View.VISIBLE
        val startTime = System.currentTimeMillis()

        RetrofitClient.apiService.getFeed(20, true)
            .enqueue(object : Callback<FeedResponse> {
                override fun onResponse(
                    call: Call<FeedResponse>,
                    response: Response<FeedResponse>
                ) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L

                    handler.postDelayed({
                        isLoading = false
                        loadingLayout.visibility = View.GONE

                        if (response.isSuccessful) {
                            val feedResponse = response.body()
                            val posts = feedResponse?.post_list ?: emptyList()
                            hasMore = feedResponse?.has_more == 1

                            // 过滤和处理数据：只保留包含相同tag的帖子
                            val filteredPosts = filterPostsByTag(posts, searchTag)

                            postList.clear()
                            postList.addAll(filteredPosts)

                            adapter = PostAdapter(postList) { post, view ->
                                // 获取卡片在屏幕中的位置
                                val location = IntArray(2)
                                view.getLocationOnScreen(location)
                                val x = location[0]
                                val y = location[1]
                                val width = view.width
                                val height = view.height

                                val intent = Intent(this@TagSearchActivity, com.example.varylife.ui.community.PostDetailActivity::class.java)
                                intent.putExtra("post_data", post)
                                intent.putExtra("start_x", x)
                                intent.putExtra("start_y", y)
                                intent.putExtra("start_width", width)
                                intent.putExtra("start_height", height)
                                detailLauncher.launch(intent)
                            }
                            recyclerView.adapter = adapter

                            // 显示空状态
                            if (postList.isEmpty()) {
                                emptyText.visibility = View.VISIBLE
                                recyclerView.visibility = View.GONE
                            } else {
                                emptyText.visibility = View.GONE
                                recyclerView.visibility = View.VISIBLE
                            }

                            Log.d("TAG_SEARCH", "搜索tag: $searchTag, 获取 ${posts.size} 个作品, 过滤后: ${filteredPosts.size}")
                        }
                    }, remainingTime)
                }

                override fun onFailure(call: Call<FeedResponse>, t: Throwable) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L

                    handler.postDelayed({
                        isLoading = false
                        loadingLayout.visibility = View.GONE
                        Log.e("TAG_SEARCH", "加载失败: ${t.message}")
                    }, remainingTime)
                }
            })
    }

    private fun loadMoreFeed() {
        if (isLoading || !hasMore) return

        isLoading = true
        adapter?.isLoading = true
        val startTime = System.currentTimeMillis()

        RetrofitClient.apiService.getFeed(20, true)
            .enqueue(object : Callback<FeedResponse> {
                override fun onResponse(
                    call: Call<FeedResponse>,
                    response: Response<FeedResponse>
                ) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L

                    handler.postDelayed({
                        isLoading = false
                        adapter?.isLoading = false

                        if (response.isSuccessful) {
                            val feedResponse = response.body()
                            val newPosts = feedResponse?.post_list ?: emptyList()
                            hasMore = feedResponse?.has_more == 1

                            // 过滤和处理新数据
                            val existingPostIds = postList.map { it.post_id }.toSet()
                            val filteredNewPosts = filterPostsByTag(newPosts, searchTag)
                                .filter { it.post_id !in existingPostIds }

                            if (filteredNewPosts.isNotEmpty()) {
                                adapter?.addPosts(filteredNewPosts)
                                Log.d("TAG_SEARCH", "加载更多: ${newPosts.size} 个作品, 过滤后: ${filteredNewPosts.size}")
                            }
                        }
                    }, remainingTime)
                }

                override fun onFailure(call: Call<FeedResponse>, t: Throwable) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L

                    handler.postDelayed({
                        isLoading = false
                        adapter?.isLoading = false
                        Log.e("TAG_SEARCH", "加载更多失败: ${t.message}")
                    }, remainingTime)
                }
            })
    }

    /**
     * 过滤帖子，只保留包含指定tag的帖子
     */
    private fun filterPostsByTag(posts: List<Post>, searchTag: String): List<Post> {
        if (searchTag.isEmpty()) return emptyList()

        return posts.filter { post ->
            // 检查帖子是否包含指定的tag
            val hashtags = post.hashtag ?: emptyList()
            if (hashtags.isEmpty()) return@filter false

            // 从content中提取tag文本，检查是否包含搜索的tag
            val content = post.content ?: ""
            hashtags.any { tag ->
                if (tag.start >= 0 && tag.end > tag.start && tag.end <= content.length) {
                    val tagText = content.substring(tag.start + 1, tag.end) // +1 跳过 #
                    tagText.equals(searchTag, ignoreCase = true)
                } else {
                    false
                }
            }
        }.filter { post ->
            // 同时验证封面是否正确
            isValidPost(post)
        }
    }

    /**
     * 验证帖子是否有效
     */
    private fun isValidPost(post: Post): Boolean {
        val validClip = post.clips.firstOrNull { clip ->
            (clip.type == 0 || clip.type == 1) &&
            clip.url.isNotBlank() &&
            clip.width > 0 && clip.height > 0
        }
        return validClip != null
    }

    /**
     * 为 StaggeredGridLayoutManager 添加列间距和行间距的 ItemDecoration
     */
    private class StaggeredGridItemDecoration(
        private val columnSpacing: Int,
        private val rowSpacing: Int
    ) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: android.graphics.Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val columnSpacingPx = (columnSpacing * parent.context.resources.displayMetrics.density).toInt()
            val rowSpacingPx = (rowSpacing * parent.context.resources.displayMetrics.density).toInt()

            val layoutParams = view.layoutParams as? StaggeredGridLayoutManager.LayoutParams
            var spanIndex = layoutParams?.spanIndex ?: -1

            if (spanIndex == -1) {
                if (view.left > 0 && parent.width > 0) {
                    val halfWidth = parent.width / 2
                    spanIndex = if (view.left < halfWidth) 0 else 1
                } else {
                    val position = parent.getChildAdapterPosition(view)
                    if (position != RecyclerView.NO_POSITION) {
                        spanIndex = position % 2
                    } else {
                        spanIndex = 0
                    }
                }
            }

            if (spanIndex == 0) {
                outRect.right = columnSpacingPx / 2
                outRect.left = 0
            } else {
                outRect.left = columnSpacingPx / 2
                outRect.right = 0
            }

            outRect.top = rowSpacingPx / 2
            outRect.bottom = rowSpacingPx / 2
        }
    }
}

