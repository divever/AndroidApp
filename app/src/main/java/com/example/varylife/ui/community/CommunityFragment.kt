package com.example.varylife.ui.community

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import com.example.varylife.ui.postDetail.PostDetailActivity

class CommunityFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_community, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.recyclerCommunity)
        recyclerView.layoutManager =
            StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        loadFeed()
    }

    private fun loadFeed() {
        RetrofitClient.apiService.getFeed(20, false)
            .enqueue(object : Callback<FeedResponse> {
                override fun onResponse(
                    call: Call<FeedResponse>,
                    response: Response<FeedResponse>
                ) {
                    if (response.isSuccessful) {
                        val posts = response.body()?.post_list ?: emptyList()

                        recyclerView.adapter = PostAdapter(posts) { post ->
                            // 点击跳转
                            val intent = Intent(requireContext(), PostDetailActivity::class.java)
                            intent.putExtra("post", post)  // 直接传整个对象
                            startActivity(intent)
                        }

                        Log.d("COMMUNITY", "获取 ${posts.size} 个作品")
                    }
                }

                override fun onFailure(call: Call<FeedResponse>, t: Throwable) {
                    Log.e("COMMUNITY", "加载失败: ${t.message}")
                }
            })
    }
}
