package com.suhasofficially.vault.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suhasofficially.vault.data.model.Account
import com.suhasofficially.vault.data.model.VaultTransaction
import com.suhasofficially.vault.ui.formatCurrency
import com.suhasofficially.vault.ui.TransactionDetailBottomSheet
import com.suhasofficially.vault.ui.EditTransactionBottomSheet
import com.suhasofficially.vault.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(viewModel: MainViewModel) {
    val accounts by viewModel.accounts.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val debts by viewModel.debts.collectAsState(initial = emptyList())
    val loans by viewModel.loans.collectAsState(initial = emptyList())
    val savingsGoals by viewModel.savingsGoals.collectAsState(initial = emptyList())
    
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val accentColor by viewModel.accentColor.collectAsState()
    val isBalanceVisible by viewModel.isBalanceVisible.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState(initial = "₹")

    val categories by viewModel.categories.collectAsState(initial = emptyList())
    
    var selectedTransaction by remember { mutableStateOf<VaultTransaction?>(null) }
    var showEditTxSheet by remember { mutableStateOf(false) }
    var transactionToEdit by remember { mutableStateOf<VaultTransaction?>(null) }

    val pagerState = rememberPagerState(pageCount = { accounts.size })
    val selectedAccount = accounts.getOrNull(pagerState.currentPage)

    val accountTransactions = remember(selectedAccount, transactions) {
        transactions.filter { 
            it.accountId == selectedAccount?.id 
        }.sortedByDescending { it.date.toLongOrNull() ?: 0L }
    }

    val backgroundColor = if (isDarkMode) Color.Black else LightBg
    val textColor = if (isDarkMode) Color.White else LightTextPrimary
    val currentAccent = if (!isDarkMode && accentColor == LimeGreen) LightAccent else accentColor

    Scaffold(
        containerColor = backgroundColor,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "ACCOUNTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = currentAccent
                    )
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleBalanceVisibility() }) {
                        Icon(
                            imageVector = if (isBalanceVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle Visibility",
                            tint = currentAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                ),
                windowInsets = WindowInsets(top = 0.dp)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (accounts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No accounts added", color = textColor.copy(alpha = 0.5f))
                }
            } else {
                // Account Card Carousel
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    pageSpacing = 16.dp
                ) { page ->
                    val account = accounts[page]
                    val accTransactions = transactions.filter { it.accountId == account.id }
                    val income = accTransactions.filter { it.type == "income" }.sumOf { it.amount }
                    val expense = accTransactions.filter { it.type == "expense" }.sumOf { it.amount }

                    AccountCardView(
                        account = account,
                        isBalanceVisible = isBalanceVisible,
                        currencySymbol = currencySymbol,
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        showIncome = true,
                        income = income,
                        expense = expense,
                        accentColor = currentAccent
                    )
                }

                // Dot Indicators
                Row(
                    Modifier
                        .height(20.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(accounts.size) { iteration ->
                        val color = if (pagerState.currentPage == iteration) currentAccent else currentAccent.copy(alpha = 0.2f)
                        Box(
                            modifier = Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(color)
                                .size(6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Recent Transactions Header
                Text(
                    "Recent transactions",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = currentAccent,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Transaction List
                val groupedTransactions = remember(accountTransactions) {
                    accountTransactions.groupBy { tx ->
                        val date = tx.date.toLongOrNull() ?: 0L
                        SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date(date))
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groupedTransactions.forEach { (date, txs) ->
                        val dailyIncome = txs.filter { it.type == "income" }.sumOf { it.amount }
                        val dailyExpense = txs.filter { it.type == "expense" }.sumOf { it.amount }
                        
                        item {
                            DateGroupHeader(
                                dateLabel = date.uppercase(),
                                dailyIncome = dailyIncome,
                                dailyExpense = dailyExpense,
                                currencySymbol = currencySymbol,
                                isDarkMode = isDarkMode,
                                isVisible = isBalanceVisible
                            )
                        }
                        items(txs) { transaction ->
                            val category = categories.find { it.name == transaction.category }
                            val debt = debts.find { it.id == transaction.debtId }
                            val loan = loans.find { it.id == transaction.loanId }
                            val goal = savingsGoals.find { it.id == transaction.linkedGoalId }
                            
                            TransactionListItem(
                                transaction = transaction,
                                category = category,
                                accountName = accounts.find { it.id == transaction.accountId }?.name ?: "Unknown",
                                currencySymbol = currencySymbol,
                                isDarkMode = isDarkMode,
                                isBalanceVisible = isBalanceVisible,
                                debt = debt,
                                loan = loan,
                                goal = goal,
                                onClick = { 
                                    selectedTransaction = transaction 
                                }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (selectedTransaction != null) {
        TransactionDetailBottomSheet(
            transaction = selectedTransaction!!,
            category = categories.find { it.name == selectedTransaction?.category },
            account = accounts.find { it.id == selectedTransaction?.accountId },
            debt = debts.find { it.id == selectedTransaction?.debtId },
            loan = loans.find { it.id == selectedTransaction?.loanId },
            goal = savingsGoals.find { it.id == selectedTransaction?.linkedGoalId },
            currencySymbol = currencySymbol,
            accentColor = currentAccent,
            onDismiss = { selectedTransaction = null },
            onDelete = {
                viewModel.deleteTransaction(it)
                selectedTransaction = null
            },
            onEdit = {
                transactionToEdit = it
                showEditTxSheet = true
                selectedTransaction = null
            }
        )
    }

    if (showEditTxSheet && transactionToEdit != null) {
        EditTransactionBottomSheet(
            viewModel = viewModel,
            transaction = transactionToEdit!!,
            onDismiss = {
                showEditTxSheet = false
                transactionToEdit = null
            },
            onSave = { updatedTx ->
                viewModel.updateTransaction(updatedTx)
                showEditTxSheet = false
                transactionToEdit = null
            }
        )
    }
}
