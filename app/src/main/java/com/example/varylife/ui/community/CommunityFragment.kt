package com.example.varylife.ui.community

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.example.varylife.R
import com.example.varylife.models.FeedResponse
import com.example.varylife.models.Post
import com.example.varylife.network.RetrofitClient
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class CommunityFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var refreshHeader: LinearLayout
    private lateinit var refreshProgress: ProgressBar
    private lateinit var refreshText: TextView
    private var adapter: PostAdapter? = null
    private val postList = mutableListOf<Post>()
    private var isLoading = false
    private var hasMore = true
    private var isRefreshing = false
    private var lastY = 0f
    private var pullDistance = 0f
    private var isPulling = false // 标记是否正在下拉
    private val handler = Handler(Looper.getMainLooper())
    private val SHOW_REFRESH_THRESHOLD = 80f // 显示刷新提示的最小距离（dp转px后约80px）
    private val PULL_THRESHOLD = 150f // 下拉阈值，超过这个距离触发刷新（dp转px后约150px）
    private val MIN_PULL_DELTA = 10f // 最小移动距离，超过这个距离才开始累积下拉距离

    // Activity Result Launcher 用于接收详情页返回的结果
    private lateinit var detailLauncher: androidx.activity.result.ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 在 onCreate 中注册 Activity Result Launcher
        detailLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            // 当从详情页返回时，刷新列表以同步点赞状态和数量
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                adapter?.notifyDataSetChanged()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_community, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recyclerCommunity)
        refreshHeader = view.findViewById(R.id.refreshHeader)
        refreshProgress = view.findViewById(R.id.refreshProgress)
        refreshText = view.findViewById(R.id.refreshText)
        
        // 1. 先创建 layoutManager
        val layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        // 2. 设置禁止重新分配列
        layoutManager.gapStrategy = StaggeredGridLayoutManager.GAP_HANDLING_NONE

        // 3. 把 layoutManager 放进 recyclerView
        recyclerView.layoutManager = layoutManager

        // 添加列间距和行间距
        recyclerView.addItemDecoration(StaggeredGridItemDecoration(8, 12)) // 8dp 的列间距，12dp 的行间距

        // 关键：让顶部对齐正常，并在滚动后刷新装饰以确保间距正确
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)

                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    layoutManager.invalidateSpanAssignments()
                    // 刷新装饰以确保间距正确应用
                    recyclerView.post {
                        recyclerView.invalidateItemDecorations()
                    }
                }
            }

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                
                // 检测是否滑动到底部
                if (dy > 0) { // 向下滑动
                    val visibleItemCount = layoutManager.childCount
                    val totalItemCount = layoutManager.itemCount
                    val firstVisibleItemPositions = layoutManager.findFirstVisibleItemPositions(null)
                    val firstVisibleItemPosition = firstVisibleItemPositions.minOrNull() ?: 0

                    // 当接近底部时（剩余3个item时）触发加载更多
                    if (!isLoading && hasMore && 
                        (firstVisibleItemPosition + visibleItemCount) >= totalItemCount - 3) {
                        loadMoreFeed()
                    }
                }
                
                // 检测是否在顶部
                checkPullToRefresh()
            }
        })
        
        // 设置触摸事件监听，实现下拉刷新
        recyclerView.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastY = event.y
                    pullDistance = 0f
                    isPulling = false // 重置下拉状态
                }
                MotionEvent.ACTION_MOVE -> {
                    val currentY = event.y
                    val deltaY = currentY - lastY
                    
                    // 检查是否在顶部且向下拉动
                    if (isAtTop() && deltaY > 0 && !isRefreshing && !isLoading) {
                        // 只有移动距离超过最小阈值，或者已经开始下拉，才开始累积距离
                        if (!isPulling && deltaY >= MIN_PULL_DELTA) {
                            // 第一次超过最小移动距离，开始下拉
                            isPulling = true
                            pullDistance = deltaY
                        } else if (isPulling) {
                            // 已经在下拉状态，继续累积距离
                            pullDistance += deltaY
                        }
                        
                        // 只有下拉距离超过显示阈值才显示刷新提示
                        if (isPulling && pullDistance >= SHOW_REFRESH_THRESHOLD) {
                            updateRefreshHeader(pullDistance)
                            // 阻止 RecyclerView 滚动，实现下拉效果
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        } else {
                            // 距离不够，不显示刷新提示
                            resetRefreshHeader()
                            if (!isPulling) {
                                v.parent?.requestDisallowInterceptTouchEvent(false)
                            }
                        }
                    } else if (isPulling && deltaY < 0) {
                        // 向上滑动，减少下拉距离
                        pullDistance = (pullDistance + deltaY).coerceAtLeast(0f)
                        if (pullDistance >= SHOW_REFRESH_THRESHOLD) {
                            updateRefreshHeader(pullDistance)
                        } else {
                            resetRefreshHeader()
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                            // 如果下拉距离归零，重置下拉状态
                            if (pullDistance <= 0) {
                                isPulling = false
                            }
                        }
                    } else if (isPulling && deltaY <= 0) {
                        // 如果已经在下拉状态但向上移动，重置状态
                        isPulling = false
                        pullDistance = 0f
                        resetRefreshHeader()
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                    lastY = currentY
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    if (isPulling && pullDistance >= PULL_THRESHOLD && !isRefreshing && !isLoading) {
                        // 触发刷新
                        startRefresh()
                    } else {
                        // 重置
                        resetRefreshHeader()
                    }
                    pullDistance = 0f
                    isPulling = false
                }
            }
            false // 不拦截事件，让 RecyclerView 正常处理
        }

        loadFeed()
    }

    private fun loadFeed() {
        if (isLoading) return
        isLoading = true
        val startTime = System.currentTimeMillis()
        
        RetrofitClient.apiService.getFeed(20, true)
            .enqueue(object : Callback<FeedResponse> {
                override fun onResponse(
                    call: Call<FeedResponse>,
                    response: Response<FeedResponse>
                ) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L // 至少显示1秒
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L
                    
                    handler.postDelayed({
                        isLoading = false
                    if (response.isSuccessful) {
                            val feedResponse = response.body()
                            val posts = feedResponse?.post_list ?: emptyList()
                            hasMore = feedResponse?.has_more == 1

                            // 过滤和处理数据
                            val filteredPosts = filterAndValidatePosts(posts)
                            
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

                            // 1. 构造 Intent，准备跳转
                            val intent = Intent(requireContext(), PostDetailActivity::class.java)

                            // 2. 把这条卡片的数据和位置信息带到详情页
                            intent.putExtra("post_data", post)
                            intent.putExtra("start_x", x)
                            intent.putExtra("start_y", y)
                            intent.putExtra("start_width", width)
                            intent.putExtra("start_height", height)

                            // 3. 使用 launcher 跳转，以便接收返回结果
                            detailLauncher.launch(intent)
                            }
                            recyclerView.adapter = adapter

                            Log.d("COMMUNITY", "获取 ${posts.size} 个作品, 过滤后: ${filteredPosts.size}, hasMore: $hasMore")
                        }
                    }, remainingTime)
                }

                override fun onFailure(call: Call<FeedResponse>, t: Throwable) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L
                    
                    handler.postDelayed({
                        isLoading = false
                        Log.e("COMMUNITY", "加载失败: ${t.message}")
                    }, remainingTime)
                }
            })
    }

    /**
     * 检查是否在列表顶部
     */
    private fun isAtTop(): Boolean {
        val layoutManager = recyclerView.layoutManager as? StaggeredGridLayoutManager ?: return false
        val firstVisibleItemPositions = layoutManager.findFirstVisibleItemPositions(null)
        val firstVisibleItemPosition = firstVisibleItemPositions.minOrNull() ?: 0
        return firstVisibleItemPosition == 0 && recyclerView.canScrollVertically(-1).not()
    }

    /**
     * 更新刷新头部视图
     */
    private fun updateRefreshHeader(distance: Float) {
        // 只有距离超过显示阈值才显示
        if (distance >= SHOW_REFRESH_THRESHOLD) {
            refreshHeader.visibility = View.VISIBLE
            val progress = ((distance - SHOW_REFRESH_THRESHOLD) / (PULL_THRESHOLD - SHOW_REFRESH_THRESHOLD) * 100).toInt().coerceIn(0, 100)
            
            if (distance >= PULL_THRESHOLD) {
                refreshText.text = "松开刷新"
            } else {
                refreshText.text = "下拉刷新"
            }
        } else {
            refreshHeader.visibility = View.GONE
        }
    }

    /**
     * 重置刷新头部视图
     */
    private fun resetRefreshHeader() {
        refreshHeader.visibility = View.GONE
        pullDistance = 0f
        isPulling = false
    }

    /**
     * 开始刷新
     */
    private fun startRefresh() {
        if (isRefreshing || isLoading) return
        
        isRefreshing = true
        refreshHeader.visibility = View.VISIBLE
        refreshText.text = "正在刷新..."
        refreshProgress.visibility = View.VISIBLE
        
        refreshFeed()
    }

    /**
     * 下拉刷新功能
     */
    private fun refreshFeed() {
        if (isLoading) {
            isRefreshing = false
            resetRefreshHeader()
            return
        }
        
        isLoading = true
        val startTime = System.currentTimeMillis()
        
        RetrofitClient.apiService.getFeed(20, true)
            .enqueue(object : Callback<FeedResponse> {
                override fun onResponse(
                    call: Call<FeedResponse>,
                    response: Response<FeedResponse>
                ) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L // 至少显示1秒
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L
                    
                    handler.postDelayed({
                        isLoading = false
                        isRefreshing = false
                        resetRefreshHeader()
                        
                        if (response.isSuccessful) {
                            val feedResponse = response.body()
                            val posts = feedResponse?.post_list ?: emptyList()
                            hasMore = feedResponse?.has_more == 1

                            // 过滤和处理数据
                            val filteredPosts = filterAndValidatePosts(posts)
                            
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

                                // 1. 构造 Intent，准备跳转
                                val intent = Intent(requireContext(), PostDetailActivity::class.java)

                                // 2. 把这条卡片的数据和位置信息带到详情页
                                intent.putExtra("post_data", post)
                                intent.putExtra("start_x", x)
                                intent.putExtra("start_y", y)
                                intent.putExtra("start_width", width)
                                intent.putExtra("start_height", height)

                                // 3. 使用 launcher 跳转，以便接收返回结果
                                detailLauncher.launch(intent)
                            }
                            recyclerView.adapter = adapter

                            Log.d("COMMUNITY", "刷新获取 ${posts.size} 个作品, 过滤后: ${filteredPosts.size}, hasMore: $hasMore")
                        }
                    }, remainingTime)
                }

                override fun onFailure(call: Call<FeedResponse>, t: Throwable) {
                    val elapsedTime = System.currentTimeMillis() - startTime
                    val minDisplayTime = 1000L
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L
                    
                    handler.postDelayed({
                        isLoading = false
                        isRefreshing = false
                        resetRefreshHeader()
                        Log.e("COMMUNITY", "刷新失败: ${t.message}")
                    }, remainingTime)
                }
            })
    }
    
    /**
     * 检查是否需要显示下拉刷新提示
     */
    private fun checkPullToRefresh() {
        // 这个方法可以在滚动时检查状态，但主要逻辑在触摸事件中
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
                    val minDisplayTime = 1000L // 至少显示1秒
                    val remainingTime = if (elapsedTime < minDisplayTime) minDisplayTime - elapsedTime else 0L
                    
                    handler.postDelayed({
                        isLoading = false
                        adapter?.isLoading = false

                        if (response.isSuccessful) {
                            val feedResponse = response.body()
                            val newPosts = feedResponse?.post_list ?: emptyList()
                            hasMore = feedResponse?.has_more == 1

                            // 过滤和处理新数据，去除与现有列表重复的项
                            val existingPostIds = postList.map { it.post_id }.toSet()
                            val filteredNewPosts = filterAndValidatePosts(newPosts)
                                .filter { it.post_id !in existingPostIds }

                            if (filteredNewPosts.isNotEmpty()) {
                                adapter?.addPosts(filteredNewPosts)
                                Log.d("COMMUNITY", "加载更多: ${newPosts.size} 个作品, 过滤后: ${filteredNewPosts.size}, hasMore: $hasMore")
                            } else {
                                Log.d("COMMUNITY", "加载更多: 所有新数据都是重复的或无效的")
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
                        Log.e("COMMUNITY", "加载更多失败: ${t.message}")
                    }, remainingTime)
                }
            })
    }

    /**
     * 过滤和验证帖子数据
     * 1. 去除重复的帖子（基于 post_id）
     * 2. 验证封面是否正确（检查是否有有效的 clip）
     */
    private fun filterAndValidatePosts(posts: List<Post>): List<Post> {
        // 1. 去除重复的帖子（基于 post_id）
        val uniquePosts = posts.distinctBy { it.post_id }
        
        // 2. 验证封面是否正确
        val validPosts = uniquePosts.filter { post ->
            isValidPost(post)
        }
        
        val duplicateCount = posts.size - uniquePosts.size
        val invalidCount = uniquePosts.size - validPosts.size
        
        if (duplicateCount > 0) {
            Log.d("COMMUNITY", "检测到 $duplicateCount 个重复的帖子")
        }
        if (invalidCount > 0) {
            Log.d("COMMUNITY", "检测到 $invalidCount 个无效的帖子（封面不正确）")
        }
        
        return validPosts
    }

    /**
     * 验证帖子是否有效
     * 检查是否有有效的封面（clip）
     */
    private fun isValidPost(post: Post): Boolean {
        // 检查是否有有效的 clip（封面）
        val validClip = post.clips.firstOrNull { clip ->
            // clip 类型必须是图片(0)或视频(1)
            (clip.type == 0 || clip.type == 1) &&
            // url 不能为空
            clip.url.isNotBlank() &&
            // 宽度和高度应该大于0
            clip.width > 0 && clip.height > 0
        }
        
        return validClip != null
    }

    /**
     * 为 StaggeredGridLayoutManager 添加列间距和行间距的 ItemDecoration
     * @param columnSpacing 列之间的间距（dp）
     * @param rowSpacing 同一列中卡片之间的垂直间距（dp）
     */
    private class StaggeredGridItemDecoration(
        private val columnSpacing: Int,
        private val rowSpacing: Int
    ) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            val columnSpacingPx = (columnSpacing * parent.context.resources.displayMetrics.density).toInt()
            val rowSpacingPx = (rowSpacing * parent.context.resources.displayMetrics.density).toInt()

            // 获取当前 item 所在的列索引
            val layoutParams = view.layoutParams as? StaggeredGridLayoutManager.LayoutParams
            var spanIndex = layoutParams?.spanIndex ?: -1

            // 如果 spanIndex 无效（-1），尝试备用方法
            if (spanIndex == -1) {
                // 方法1：如果 view 已经布局，通过其位置判断
                if (view.left > 0 && parent.width > 0) {
                    val halfWidth = parent.width / 2
                    spanIndex = if (view.left < halfWidth) 0 else 1
                } else {
                    // 方法2：通过 position 估算（作为最后手段）
                    val position = parent.getChildAdapterPosition(view)
                    if (position != RecyclerView.NO_POSITION) {
                        spanIndex = position % 2
                    } else {
                        // 默认左列
                        spanIndex = 0
                    }
                }
            }

            // 列间距：左列右边距，右列左边距
            // 确保无论何时都能正确应用间距
            if (spanIndex == 0) {
                // 左列：右边距为间距的一半
                outRect.right = columnSpacingPx / 2
                outRect.left = 0
            } else {
                // 右列：左边距为间距的一半
                outRect.left = columnSpacingPx / 2
                outRect.right = 0
            }

            // 行间距：所有 item 都添加上下间距
            outRect.top = rowSpacingPx / 2
            outRect.bottom = rowSpacingPx / 2
        }
    }
}
