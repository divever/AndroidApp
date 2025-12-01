package com.example.varylife

import android.os.Bundle
import android.widget.Button
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.varylife.ui.AddFragment
import com.example.varylife.ui.FriendFragment
import com.example.varylife.ui.HomeFragment
import com.example.varylife.ui.MeFragment
import com.example.varylife.ui.MessageFragment
import com.example.varylife.ui.community.CommunityFragment

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.fragment_container)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        //寻找底部按钮
        val btnHome = findViewById<Button>(R.id.btn_home)
        val btnFriend = findViewById<Button>(R.id.btn_friend)
        val btnAdd = findViewById<Button>(R.id.btn_add)
        val btnMessage = findViewById<Button>(R.id.btn_message)
        val btnMe = findViewById<Button>(R.id.btn_me)

        // 底部按钮列表
        val buttons = listOf(btnHome, btnFriend, btnAdd, btnMessage, btnMe)

        // 默认显示首页
        replaceFragment(HomeFragment())

        // 按钮点击切换 Fragment
        btnHome.setOnClickListener {
            buttons.forEach { it.isSelected = false }
            btnHome.isSelected = true
            replaceFragment(HomeFragment())
        }
        btnFriend.setOnClickListener {
            buttons.forEach { it.isSelected = false }
            btnFriend.isSelected = true
            replaceFragment(FriendFragment())
        }
        btnAdd.setOnClickListener {
            replaceFragment(AddFragment())
        }
        btnMessage.setOnClickListener {
            buttons.forEach { it.isSelected = false }
            btnMessage.isSelected = true
            replaceFragment(MessageFragment())
        }
        btnMe.setOnClickListener {
            buttons.forEach { it.isSelected = false }
            btnMe.isSelected = true
            replaceFragment(MeFragment())
        }

        //冷启首页为点击态
        btnHome.isSelected = true
        replaceFragment(HomeFragment())

    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment) // 只替换上方内容
            .commit()
    }

}

