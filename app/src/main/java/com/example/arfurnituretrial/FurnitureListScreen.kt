package com.example.arfurnituretrial

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.rememberImagePainter

@Composable
fun FurnitureListScreen(navController: NavController) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(8.dp)
    ) {
        items(furnitureList) {
            FurnitureListItem(furniture = it, navController = navController)
        }
    }
}

@Composable
fun FurnitureListItem(furniture: Furniture, navController: NavController) {
    Card(
        modifier = Modifier
            .padding(8.dp)
            .fillMaxWidth()
            .clickable { navController.navigate("details/${furniture.id}") },
    ) {
        Column {
            Image(
                painter = rememberImagePainter(data = furniture.imageUrl),
                contentDescription = furniture.name,
                modifier = Modifier
                    .height(150.dp)
                    .fillMaxWidth(),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.padding(8.dp)) {
                Text(text = furniture.name, style = MaterialTheme.typography.bodyLarge)
                Text(text = "$${furniture.price}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
