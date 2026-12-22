package nl.carsharing.app.sample

import nl.carsharing.app.ui.viewmodels.RentalTermsForm

internal object SampleRentalTerms {
    val form = RentalTermsForm(
        pricePerDay = "45,00",
        pickupLocation = SampleCars.terms.pickupAddress,
        pickupTimeStart = "0800",
        pickupTimeEnd = "2000",
        returnLocation = SampleCars.terms.returnAddress,
        returnTimeStart = "0800",
        returnTimeEnd = "2200"
    )
}
