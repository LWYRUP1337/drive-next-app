package com.example.myapplication.ui.rental

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import com.example.myapplication.R
import com.example.myapplication.data.CarRepository
import com.example.myapplication.data.RentalQuote
import com.example.myapplication.data.currentDriver
import com.example.myapplication.domain.Car
import com.example.myapplication.ui.common.showError
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

class CheckoutFragment : RentalScreen() {
    private var start = LocalDate.now().plusDays(1)
    private var end = start.plusDays(1)
    private var request = UUID.randomUUID().toString()
    private var saving = false
    private var picker: DatePickerDialog? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        savedInstanceState?.let {
            start = LocalDate.ofEpochDay(it.getLong("start"))
            end = LocalDate.ofEpochDay(it.getLong("end"))
            request = checkNotNull(it.getString("request"))
        }
        header(getString(R.string.rental_checkout))
        load { render(CarRepository().getCar(requireArguments().getLong("car_id")).getOrThrow()) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("start", start.toEpochDay())
        outState.putLong("end", end.toEpochDay())
        outState.putString("request", request)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        picker?.dismiss()
        picker = null
        super.onDestroyView()
    }

    private fun render(car: Car) {
        body.removeAllViews()
        footer.removeAllViews()
        val quote = RentalQuote(start, end, car.pricePerDay)
        body.carCard(car)
        body.action("Начало аренды · 08:00, ${date(start)}", outlined = true) {
            if (!saving) pickDate(start, LocalDate.now()) { selected ->
                start = selected
                if (end <= start) end = start.plusDays(1)
                render(car)
            }
        }
        body.action("Конец аренды · 08:00, ${date(end)}", outlined = true) {
            if (!saving) pickDate(end, start.plusDays(1)) { selected ->
                end = selected
                render(car)
            }
        }
        body.label(address(car))
        body.showQuote(quote)
        footer.action("Продолжить") { button ->
            change(button, "Не удалось создать бронирование. Попробуйте снова.") {
                saving = true
                try {
                    val driver = currentDriver()
                    if (store.reserve(driver, car, quote, request)) {
                        host.showBookingSuccess()
                    } else {
                        requireContext().showError("У вас уже есть бронирование этого автомобиля на выбранные даты.")
                    }
                } finally {
                    saving = false
                }
            }
        }
    }

    private fun LinearLayout.showQuote(quote: RentalQuote) {
        row("Аренда × ${quote.days} сут.", money(quote.rent))
        row("Страховка × ${quote.days} сут.", money(quote.insurance))
        row("Итого", money(quote.total))
        row("Возвращаемый депозит", money(quote.deposit))
    }

    private fun pickDate(initial: LocalDate, minimum: LocalDate, onDate: (LocalDate) -> Unit) {
        fun millis(date: LocalDate) = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val selected = maxOf(initial, minimum)
        picker = DatePickerDialog(requireContext(), { _, year, month, day ->
            onDate(LocalDate.of(year, month + 1, day))
        }, selected.year, selected.monthValue - 1, selected.dayOfMonth).also {
            it.datePicker.minDate = millis(minimum)
            it.show()
        }
    }
}
