package com.mizanflow.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mizanflow.data.AccountRepository
import com.mizanflow.data.BankCardRepository

class BankCardsViewModelFactory(
    private val cards: BankCardRepository,
    private val accounts: AccountRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BankCardsViewModel::class.java)) {
            return BankCardsViewModel(cards, accounts.observeActive()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
