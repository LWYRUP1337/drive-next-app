package com.example.myapplication.ui.rental

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.example.myapplication.R

class BookingSuccessFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        header("Удачной поездки", back = false)
        body.gravity = Gravity.CENTER_HORIZONTAL
        body.addView(ImageView(requireContext()).apply {
            setImageResource(R.drawable.ic_success)
        }, LinearLayout.LayoutParams(dp(72), dp(72)).apply { topMargin = dp(100) })
        body.label("Бронирование успешно создано", heading = true).gravity = Gravity.CENTER
        footer.action("Перейти к своим бронированиям", outlined = true) { host.showBookings() }
        footer.action("Домой") { host.goHome() }
    }
}
