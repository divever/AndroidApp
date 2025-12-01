package com.example.varylife.ui

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.varylife.ui.community.CommunityFragment
import com.example.varylife.R

class HomeFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // 加载 fragment_home.xml 布局
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 获取顶栏按钮
        val btnBeijing = view.findViewById<TextView>(R.id.btn_beijing)
        val btnTuangou = view.findViewById<TextView>(R.id.btn_tuangou)
        val btnGuanzhu = view.findViewById<TextView>(R.id.btn_guanzhu)
        val btnShequ = view.findViewById<TextView>(R.id.btn_shequ)
        val btnTuijian = view.findViewById<TextView>(R.id.btn_tuijian)
        val btnSearch = view.findViewById<ImageButton>(R.id.btn_search)

        // 设置点击事件示例：点击按钮在 content_area 显示文字
        val contentArea = view.findViewById<FrameLayout>(R.id.content_area)

        fun showText(text: String) {
            contentArea.removeAllViews()
            val tv = TextView(requireContext())
            tv.text = text
            tv.textSize = 24f
            tv.gravity = Gravity.CENTER
            contentArea.addView(tv)
        }

        // 点击事件
        btnBeijing.setOnClickListener { showText("北京") }
        btnTuangou.setOnClickListener { showText("团购") }
        btnGuanzhu.setOnClickListener { showText("关注") }
        btnTuijian.setOnClickListener { showText("推荐") }
        btnSearch.setOnClickListener { showText("搜索") }

        // 社区单独 Fragment
        btnShequ.setOnClickListener {
            contentArea.removeAllViews()
            val fragment = CommunityFragment()  // 独立社区页面
            parentFragmentManager.beginTransaction()
                .replace(R.id.content_area, fragment)
                .commit()
        }

        // 默认展示社区
        val fragment = CommunityFragment()
        parentFragmentManager.beginTransaction()
            .replace(R.id.content_area, fragment)
            .commit()

    }
}