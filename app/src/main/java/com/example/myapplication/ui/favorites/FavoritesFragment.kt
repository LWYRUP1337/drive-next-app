package com.example.myapplication.ui.favorites

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.myapplication.R
import com.example.myapplication.ui.cars.CarAdapter
import com.example.myapplication.ui.rental.RentalScreen
import com.example.myapplication.ui.rental.openCar

class FavoritesFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        header(getString(R.string.tab_favorites), back = false)
        load {
            val cars = store.favorites(account())
            val scroll = view.findViewById<View>(R.id.rentalScroll)
            val list = view.findViewById<RecyclerView>(R.id.rentalList)
            val empty = view.findViewById<TextView>(R.id.rentalEmpty)
            scroll.isVisible = false
            empty.isVisible = cars.isEmpty()
            list.isVisible = cars.isNotEmpty()
            list.layoutManager = LinearLayoutManager(requireContext())
            list.adapter = CarAdapter { car, action -> openCar(car, action) }.apply { submit(cars) }
        }
    }
}
