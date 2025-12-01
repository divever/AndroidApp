package com.example.varylife.ui.community

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.varylife.R
import com.example.varylife.models.Post

class PostAdapter(
    private val list: List<Post>,
    private val onItemClick: (Post) -> Unit  // 点击回调
    ) : RecyclerView.Adapter<PostAdapter.PostViewHolder>() {

    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val img: ImageView = itemView.findViewById(R.id.imgPost)
        val title: TextView = itemView.findViewById(R.id.txtTitle)
        val author: TextView = itemView.findViewById(R.id.txtAuthor)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val item = list[position]
        holder.title.text = item.title
        holder.author.text = item.author.nickname
        val imgUrl = item.clips?.firstOrNull()?.url

        holder.img.load(imgUrl) {
            placeholder(R.color.grey)
            //error(R.drawable.error)
            crossfade(true)
        }
        // 整个 Card 点击事件
        holder.itemView.setOnClickListener {
            onItemClick(item)
        }
    }

    override fun getItemCount(): Int = list.size
}
