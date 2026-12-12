package com.example.aistudymentor.ui

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.aistudymentor.data.AuthRepository
import com.example.aistudymentor.databinding.ActivityMainBinding
import com.example.aistudymentor.ui.auth.LoginActivity

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val repo = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        setSupportActionBar(b.toolbar)

        // Lấy NavController từ FragmentContainerView.
        // KHÔNG dùng findNavController(R.id.navHost) trong onCreate —
        // lúc đó NavHostFragment chưa gắn xong và sẽ ném lỗi.
        val navHost = supportFragmentManager
            .findFragmentById(b.navHost.id) as NavHostFragment

        // Một dòng này lo hết: đổi màn hình, tô sáng tab, và giữ đúng nút Back
        b.bottomNav.setupWithNavController(navHost.navController)

        navHost.navController.addOnDestinationChangedListener { _, destination, _ ->
            supportActionBar?.title = destination.label
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Đăng xuất").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) {
            repo.logout()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}
