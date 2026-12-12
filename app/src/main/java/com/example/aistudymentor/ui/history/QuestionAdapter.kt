package com.example.aistudymentor.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.aistudymentor.R
import com.example.aistudymentor.databinding.ItemQuestionBinding
import com.example.aistudymentor.model.Question
import java.text.DateFormat
import java.util.Date

class QuestionAdapter(
    private val onBookmark: (Question) -> Unit,
    private val onOpen: (Question) -> Unit
) : ListAdapter<Question, QuestionAdapter.VH>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Question>() {
            override fun areItemsTheSame(a: Question, b: Question) = a.id == b.id
            // Question là data class nên == so sánh từng thuộc tính.
            override fun areContentsTheSame(a: Question, b: Question) = a == b
        }
    }

    class VH(val v: ItemQuestionBinding) : RecyclerView.ViewHolder(v.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val q = getItem(position)

        holder.v.txtQuestion.text = q.text
        holder.v.txtSubject.text = q.subject
        holder.v.txtDate.text = DateFormat.getDateInstance().format(Date(q.createdAt))

        holder.v.btnBookmark.setImageResource(
            if (q.bookmarked) R.drawable.ic_star_filled else R.drawable.ic_star_outline
        )

        holder.v.btnBookmark.setOnClickListener { onBookmark(q) }
        holder.v.root.setOnClickListener { onOpen(q) }
    }
}
