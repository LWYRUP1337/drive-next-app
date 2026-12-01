package com.example.myapplication.ui.listing

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.example.myapplication.R
import com.example.myapplication.ui.rental.RentalScreen

class VehicleListingSuccessFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        header("", back = false)
        body.gravity = Gravity.CENTER_HORIZONTAL
        val illustration = ImageView(requireContext()).apply {
            setImageResource(R.drawable.ic_vehicle_approved)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        body.addView(illustration, LinearLayout.LayoutParams(dp(220), dp(144)).apply { topMargin = dp(60) })
        body.label(getString(R.string.listing_success), heading = true).gravity = Gravity.CENTER
        body.label(getString(R.string.listing_approved)).gravity = Gravity.CENTER
        footer.action(getString(R.string.listing_home)) { host.goHome() }
    }
}
