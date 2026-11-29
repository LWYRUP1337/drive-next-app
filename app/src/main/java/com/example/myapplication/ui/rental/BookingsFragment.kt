package com.example.myapplication.ui.rental

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import com.example.myapplication.R

class BookingsFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        header(getString(R.string.my_bookings))
        load {
            val bookings = store.bookings(account())
            if (bookings.isEmpty()) body.label(getString(R.string.bookings_empty))
            for (booking in bookings.sortedByDescending { it.active }) {
                val name = "${booking.car.brand} ${booking.car.model}"
                if (booking.active) {
                    body.action("$name\nНачало аренды: 08:00, ${date(booking.quote.start)}", outlined = true) {
                        host.openScreen(BookingDetailsFragment().apply {
                            arguments = bundleOf("booking_id" to booking.id)
                        })
                    }
                } else {
                    body.label(name, heading = true)
                    body.label(if (booking.cancelled) "Бронирование отменено"
                        else "Аренда завершена: ${date(booking.quote.end)}")
                }
            }
        }
    }
}
