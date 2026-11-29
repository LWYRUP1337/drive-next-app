package com.example.myapplication.ui.rental

import android.os.Bundle
import android.view.View
import com.example.myapplication.ui.common.showError
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class BookingDetailsFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val id = requireArguments().getLong("booking_id")
        header("Бронирование № $id")
        load {
            val account = account()
            val booking = store.bookings(account).first { it.id == id }
            val quote = booking.quote
            body.carCard(booking.car)
            body.row("Адрес нахождения", address(booking.car))
            body.row("Начало аренды", "08:00, ${date(quote.start)}")
            body.row("Конец аренды", "08:00, ${date(quote.end)}")
            body.row("ФИО водителя", booking.driver.ifBlank { "Не указано" })
            body.row("Номер ВУ", booking.license.ifBlank { "Не указан" })
            body.row("Статус аренды", when {
                booking.cancelled -> "Отменено"
                booking.active -> "Одобрено"
                else -> "Завершено"
            })
            body.row("Аренда × ${quote.days} сут.", money(quote.rent))
            body.row("Страховка × ${quote.days} сут.", money(quote.insurance))
            body.row("Общая сумма", money(quote.total))
            if (booking.active) footer.action("Отменить бронирование") { button ->
                MaterialAlertDialogBuilder(requireContext())
                    .setMessage("Отменить это бронирование?")
                    .setNegativeButton("Оставить", null)
                    .setPositiveButton("Отменить бронирование") { _, _ ->
                        change(button, "Не удалось отменить бронирование. Попробуйте снова.") {
                            if (!store.cancel(account, id)) {
                                requireContext().showError("Бронирование уже завершено или отменено.")
                            }
                            parentFragmentManager.popBackStack()
                        }
                    }
                    .show()
            }
        }
    }
}
