package com.example.varylife.ui.postDetail

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.varylife.R
import com.example.varylife.models.Clip

class PostDetailAdapter(private val clips: List<Clip>) :
    RecyclerView.Adapter<PostDetailAdapter.ClipViewHolder>() {

    inner class ClipViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val img: ImageView = itemView.findViewById(R.id.imgPost)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClipViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post, parent, false)
        return ClipViewHolder(view)
    }

    override fun onBindViewHolder(holder: ClipViewHolder, position: Int) {
        val clip = clips[position]
        holder.img.load(clip.url) {
            placeholder(R.color.grey)
            crossfade(true)
        }

        // 隐藏多余文本
        holder.itemView.findViewById<View>(R.id.txtTitle)?.visibility = View.GONE
        holder.itemView.findViewById<View>(R.id.txtAuthor)?.visibility = View.GONE
    }

    override fun getItemCount(): Int = clips.size
}
