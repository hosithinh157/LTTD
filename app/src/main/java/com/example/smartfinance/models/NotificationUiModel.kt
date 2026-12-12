package com.example.smartfinance.models

data class NotificationItemUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val rightValue: String,
    val rightColorHex: String,
    val iconEmoji: String,
    val iconBgHex: String,
    val dateKey: String,      // yyyy-MM-dd dùng để sắp xếp
    val dateHeader: String,   // "HÔM NAY" hoặc "dd/MM/yyyy"
    val timeSort: String,     // HH:mm
    val categoryType: String, // "TRANSACTION" hoặc "BUDGET"
    val detailText: String,
    var isRead: Boolean = false
)

data class NotificationDateGroup(
    val dateHeader: String,
    val items: List<NotificationItemUi>
)