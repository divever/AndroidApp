package com.example.varylife.ui.community

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.VideoView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.example.varylife.R
import com.example.varylife.models.Clip

class PostMediaPagerAdapter(
    private val clips: List<Clip>,
    private val onVideoCompleted: ((Int) -> Unit)? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    override fun getItemCount() = clips.size

    override fun getItemViewType(position: Int): Int = clips[position].type

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        return if (viewType == 0) {  // 图片
            val view = inflater.inflate(R.layout.item_detail_image, parent, false)
            ImageHolder(view)
        } else { // 视频
            val view = inflater.inflate(R.layout.item_detail_video, parent, false)
            VideoHolder(view, onVideoCompleted)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val clip = clips[position]

        if (holder is ImageHolder) {
            holder.image.load(clip.url) {
                placeholder(R.color.grey)
                error(R.color.red)
            }
        } else if (holder is VideoHolder) {
            holder.bind(clip, position)
        }
    }

    class ImageHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val image: ImageView = itemView.findViewById(R.id.detailImage)
    }

    class VideoHolder(
        itemView: View,
        private val onVideoCompleted: ((Int) -> Unit)?
    ) : RecyclerView.ViewHolder(itemView) {
        val video: VideoView = itemView.findViewById(R.id.detailVideo)

        fun bind(clip: Clip, position: Int) {
            video.setVideoPath(clip.url)

            // 避免复用导致视频乱跳
            video.setOnPreparedListener { mp ->
                mp.isLooping = false  // 不循环，播放完成后切换
                video.start()   // 进入页面就播放
            }

            // 监听视频播放完成
            video.setOnCompletionListener {
                onVideoCompleted?.invoke(position)
            }
        }
    }
}
