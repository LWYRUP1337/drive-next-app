package com.example.myapplication.ui.rental

import android.os.Bundle
import android.view.View
import com.example.myapplication.R
import com.example.myapplication.data.CarRepository

class CarDetailsFragment : RentalScreen() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        header(getString(R.string.details))
        load {
            val car = CarRepository().getCar(requireArguments().getLong("car_id")).getOrThrow()
            val account = account()
            var favorite = store.favorites(account).any { it.id == car.id }
            fun updateHeart() {
                heart.setImageResource(if (favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
                heart.contentDescription = if (favorite) "Удалить из избранного" else "Добавить в избранное"
            }
            heart.visibility = View.VISIBLE
            updateHeart()
            heart.setOnClickListener {
                change(heart, "Не удалось ${if (favorite) "удалить из избранного" else "добавить в избранное"}. Попробуйте снова.") {
                    store.setFavorite(account, car, !favorite)
                    favorite = !favorite
                    updateHeart()
                }
            }
            body.carCard(car, large = true)
            body.label("Адрес нахождения", heading = true)
            body.label(address(car))
            body.label("Описание", heading = true)
            body.label(car.description.ifBlank { "${car.brand} ${car.model} · ${car.transmission} · ${car.fuel}" })
            footer.action(getString(R.string.book)) { openCar(car, R.string.rental_checkout) }
        }
    }
}
