/*
 * Copyright 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.example.camerax_mlkit

import android.graphics.Rect
import android.view.MotionEvent
import android.view.View

/**
 * A ViewModel for encapsulating the data for a QR Code, including the encoded data, the bounding
 * box, and the touch behavior on the QR Code.
 *
 * As is, this class only handles displaying the QR Code data if it's a URL. Other data types
 * can be handled by adding more cases of Barcode.TYPE_URL in the init block.
 */
class PriceCardViewModel(priceCard: PriceCardsImageAnalyzer.Result) {
    var boundingRect: Rect = priceCard.boundingBox!!
    var content: String = "${priceCard.description} ${Math.round(priceCard.price/priceCard.weight)} ${priceCard.meas}"
    private var weight: Double = priceCard.weight
    private var price: Double = priceCard.price
    var touchCallback = { v: View, e: MotionEvent -> false } //no-op

    init {
        touchCallback = { v: View, e: MotionEvent ->
            if (e.action == MotionEvent.ACTION_DOWN && boundingRect.contains(
                    e.getX().toInt(),
                    e.getY().toInt()
                )
            ) {
                System.out.printf("%s %s", content, Math.round(price / weight))
            }
            true // return true from the callback to signify the event was handled
        }
    }
}