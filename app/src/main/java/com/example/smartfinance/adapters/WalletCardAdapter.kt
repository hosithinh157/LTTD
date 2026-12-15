package com.example.smartfinance.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.smartfinance.R
import com.example.smartfinance.models.Wallet
import com.example.smartfinance.utils.WalletLedgerHelper

class WalletCardAdapter(
    private var wallets: List<Wallet>,
    private var selectedWalletId: Int?,
    private val onWalletClick: (Wallet) -> Unit,
    private val onEditWalletClick: (Wallet) -> Unit
) : RecyclerView.Adapter<WalletCardAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardRoot: View = view.findViewById(R.id.cardWalletRoot)
        val tvIcon: TextView = view.findViewById(R.id.tvWalletCardIcon)
        val ivEdit: ImageView = view.findViewById(R.id.ivEditWalletCard)
        val tvName: TextView = view.findViewById(R.id.tvWalletCardName)
        val tvBalance: TextView = view.findViewById(R.id.tvWalletCardBalance)
        val tvBadge: TextView = view.findViewById(R.id.tvWalletCardBadge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_wallet_card, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val wallet = wallets[position]
        val isSelected = wallet.walletId == selectedWalletId

        holder.tvIcon.text = WalletLedgerHelper.resolveWalletEmoji(wallet.name)
        holder.tvName.text = wallet.name
        holder.tvBalance.text = "${WalletLedgerHelper.formatCurrency(wallet.balance)} đ"

        if (isSelected) {
            holder.cardRoot.setBackgroundResource(R.drawable.bg_wallet_card_selected)
            holder.tvBadge.text = "Đang lọc sổ quỹ"
            holder.tvBadge.setTextColor(Color.parseColor("#066843"))
        } else {
            holder.cardRoot.setBackgroundResource(R.drawable.bg_card_white)
            holder.tvBadge.text = "Chạm để lọc sổ quỹ"
            holder.tvBadge.setTextColor(
                ContextCompat.getColor(holder.itemView.context, R.color.text_secondary)
            )
        }

        holder.cardRoot.setOnClickListener { onWalletClick(wallet) }
        holder.ivEdit.setOnClickListener { onEditWalletClick(wallet) }
    }

    override fun getItemCount(): Int = wallets.size

    fun updateData(newWallets: List<Wallet>, newSelectedWalletId: Int?) {
        wallets = newWallets
        selectedWalletId = newSelectedWalletId
        notifyDataSetChanged()
    }
}
