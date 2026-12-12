package com.example.aistudymentor.ui.dashboard

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aistudymentor.R
import com.example.aistudymentor.databinding.ItemRecentActivityBinding
import com.example.aistudymentor.model.Question
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecentActivityAdapter(
    private val onOpen: (Question) -> Unit
) : ListAdapter<Question, RecentActivityAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Question>() {
            override fun areItemsTheSame(a: Question, b: Question) = a.id == b.id
            override fun areContentsTheSame(a: Question, b: Question) = a == b
        }

        private val DATE_FORMAT = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN"))
    }

    class VH(val b: ItemRecentActivityBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemRecentActivityBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val q = getItem(position)
        val ctx = holder.b.root.context

        val title = q.text.trim().ifBlank { ctx.getString(R.string.recent_image_fallback) }
        val subject = q.subject.trim().ifBlank { "Khác" }

        holder.b.txtRecentQuestion.text = title
        holder.b.txtRecentSubject.text = subject
        holder.b.txtRecentDate.text = DATE_FORMAT.format(Date(q.createdAt))

        val isAnswered = q.answer.isNotBlank()
        val iconRes = if (isAnswered) R.drawable.ic_check_circle else R.drawable.ic_book
        val iconTint = ContextCompat.getColor(
            ctx,
            if (isAnswered) R.color.teal else R.color.brand
        )
        holder.b.imgRecentIcon.setImageResource(iconRes)
        holder.b.imgRecentIcon.setColorFilter(iconTint)

        holder.b.root.contentDescription = "$subject: $title"
        holder.b.root.setOnClickListener { onOpen(q) }
    }
}
