package com.example.varylife.ui.community

import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.bumptech.glide.Glide
import com.example.varylife.R
import com.example.varylife.models.Post
import java.util.*

class PostAdapter(
    private val list: MutableList<Post>,
    // 接收点击事件，传递 Post 和 View（用于获取位置）
    private val onItemClick: (Post, View) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val VIEW_TYPE_POST = 0
        private const val VIEW_TYPE_LOADING = 1
    }

    var isLoading = false
        set(value) {
            if (field != value) {
                field = value
                if (value) {
                    notifyItemInserted(list.size)
                } else {
                    notifyItemRemoved(list.size)
                }
            }
        }

    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val img: ImageView = itemView.findViewById(R.id.imgPost)
        val title: TextView = itemView.findViewById(R.id.txtTitle)
        val author: TextView = itemView.findViewById(R.id.txtAuthor)
        val avatar: ImageView = itemView.findViewById(R.id.imgAvatar)
        val imgLike: ImageView = itemView.findViewById(R.id.imgLike)
        val txtLikeCount: TextView = itemView.findViewById(R.id.txtLikeCount)
    }

    inner class LoadingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)

    override fun getItemViewType(position: Int): Int {
        return if (position == list.size && isLoading) {
            VIEW_TYPE_LOADING
        } else {
            VIEW_TYPE_POST
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_LOADING -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_loading, parent, false)
                LoadingViewHolder(view)
            }
            else -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_post, parent, false)
                PostViewHolder(view)
            }
        }
    }

    fun addPosts(newPosts: List<Post>) {
        val startPosition = list.size
        list.addAll(newPosts)
        notifyItemRangeInserted(startPosition, newPosts.size)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is LoadingViewHolder -> {
                // 让 loading item 占满整行（在 StaggeredGridLayoutManager 中）
                val layoutParams = holder.itemView.layoutParams
                if (layoutParams is androidx.recyclerview.widget.StaggeredGridLayoutManager.LayoutParams) {
                    layoutParams.isFullSpan = true
                }
            }
            is PostViewHolder -> {
                val item = list[position]
                bindPostViewHolder(holder, item)
            }
        }
    }

    private fun bindPostViewHolder(holder: PostViewHolder, item: Post) {

        holder.title.text = item.title
        holder.author.text = item.author.nickname

        // ---- Like Logic ----
        val context = holder.itemView.context
        val prefs = context.getSharedPreferences("post_likes", Context.MODE_PRIVATE)
        val likeStateKey = "like_state_${item.post_id}"
        val likeCountKey = "like_count_${item.post_id}"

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

        holder.txtLikeCount.text = currentCount.toString()
        holder.imgLike.setImageDrawable(ContextCompat.getDrawable(context, 
            if (isLiked) R.drawable.ic_like_on else R.drawable.ic_like_off))

        holder.imgLike.setOnClickListener {
            if (isLiked) {
                isLiked = false
                currentCount--
                holder.imgLike.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_like_off))
            } else {
                isLiked = true
                currentCount++
                holder.imgLike.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_like_on))
            }
            holder.txtLikeCount.text = currentCount.toString()
            
            with(prefs.edit()) {
                putBoolean(likeStateKey, isLiked)
                putInt(likeCountKey, currentCount)
                apply()
            }
        }

        // ---- Image Logic ----
        val clip = item.clips.firstOrNull { it.url.isNotEmpty() && (it.type == 0 || it.type == 1) }

        if (clip == null) {
            holder.itemView.visibility = View.GONE
            holder.itemView.layoutParams = RecyclerView.LayoutParams(0, 0)
        } else {
            holder.itemView.visibility = View.VISIBLE
            holder.itemView.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )

            // 清空旧图
            Glide.with(holder.img.context).clear(holder.img)
            
            if (clip.type == 0) {
                holder.img.load(clip.url) {
                    placeholder(R.color.grey)
                    error(R.color.red)
                    crossfade(true)
                }
            } else if (clip.type == 1) {
                Glide.with(holder.img.context)
                    .asBitmap()
                    .load(clip.url)
                    .frame(1_000_000)
                    .placeholder(R.color.grey)
                    .error(R.color.red)
                    .into(holder.img)
            }
        }

        // Avatar
        Glide.with(holder.avatar.context)
            .load(item.author.avatar)
            .placeholder(R.color.grey)
            .error(R.color.red)
            .circleCrop()
            .into(holder.avatar)

        // Item Click
        holder.itemView.setOnClickListener {
            onItemClick(item, holder.itemView)
        }
    }

    override fun getItemCount(): Int = list.size + if (isLoading) 1 else 0
}
