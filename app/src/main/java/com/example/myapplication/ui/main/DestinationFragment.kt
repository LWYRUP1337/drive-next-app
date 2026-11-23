package com.example.myapplication.ui.main

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.myapplication.R
import com.example.myapplication.domain.Car

class DestinationFragment : Fragment(R.layout.fragment_destination) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val args = requireArguments()
        val title = args.getInt("title")
        view.findViewById<TextView>(R.id.destinationTitle).setText(title)
        val description = view.findViewById<TextView>(R.id.destinationBody)
        when (title) {
            R.string.my_bookings -> description.setText(R.string.bookings_empty)
            R.string.add_vehicle -> description.isVisible = false
            else -> description.text = getString(R.string.car_summary,
                args.getString("brand"), args.getString("model"),
                getString(R.string.price_value, args.getInt("price")),
                args.getString("transmission"), args.getString("fuel"))
        }
        view.findViewById<View>(R.id.vehicleInput).isVisible = title == R.string.add_vehicle
        view.findViewById<View>(R.id.destinationBack).setOnClickListener { parentFragmentManager.popBackStack() }
    }

    companion object {
        fun forPage(title: Int) = DestinationFragment().apply { arguments = bundleOf("title" to title) }

        fun forCar(title: Int, car: Car) = DestinationFragment().apply {
            arguments = bundleOf("title" to title, "id" to car.id, "brand" to car.brand,
                "model" to car.model, "price" to car.pricePerDay,
                "transmission" to car.transmission, "fuel" to car.fuel)
        }
    }
}
