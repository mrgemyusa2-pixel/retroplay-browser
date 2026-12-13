package com.retroplay.browser.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.retroplay.browser.databinding.ItemSiteEntryBinding
import com.retroplay.core.model.SiteEntry

class SiteEntryAdapter(
    private val onClick: (SiteEntry) -> Unit,
    private val onRemove: (SiteEntry) -> Unit
) : RecyclerView.Adapter<SiteEntryAdapter.SiteViewHolder>() {

    private val items = mutableListOf<SiteEntry>()

    fun submitList(newItems: List<SiteEntry>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SiteViewHolder {
        val binding = ItemSiteEntryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SiteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: SiteViewHolder, position: Int) {
        val item = items[position]
        holder.binding.siteTitle.text = item.title.ifBlank { item.url }
        holder.binding.siteUrl.text = item.url
        holder.binding.root.setOnClickListener { onClick(item) }
        holder.binding.btnRemoveSite.setOnClickListener { onRemove(item) }
    }

    override fun getItemCount(): Int = items.size

    class SiteViewHolder(val binding: ItemSiteEntryBinding) :
        RecyclerView.ViewHolder(binding.root)
}
