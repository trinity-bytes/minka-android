package com.trinitybytes.minka.features.exchanges.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** D12: a gentle warning when a draft contains a phone or an email (Figma 7.07). */
class ContactDataTest {
    @Test fun `a Peruvian mobile number written in groups is a phone`() {
        assertEquals(ContactKind.PHONE, ContactData.detect("Mi número es 987 654 321"))
    }

    @Test fun `a number with the country code, dashes or no spaces is a phone`() {
        assertEquals(ContactKind.PHONE, ContactData.detect("+51 987-654-321"))
        assertEquals(ContactKind.PHONE, ContactData.detect("llámame al 987654321"))
        assertEquals(ContactKind.PHONE, ContactData.detect("fijo (01) 445.1234"))
    }

    @Test fun `an email address is an email`() {
        assertEquals(ContactKind.EMAIL, ContactData.detect("escríbeme a ana.quispe+mink@correo.com.pe"))
    }

    @Test fun `times, dates, prices and counts are not contact data`() {
        assertNull(ContactData.detect("Nos vemos el sáb 5/12 a las 10:00"))
        assertNull(ContactData.detect("Te doy 2 libros y una mesa de 150 cm"))
        assertNull(ContactData.detect("Abre de 8:00 a 20:00, del 2026"))
        assertNull(ContactData.detect(""))
    }

    @Test fun `with both, the first one in the text decides`() {
        assertEquals(ContactKind.EMAIL, ContactData.detect("ana@correo.pe o 987 654 321"))
        assertEquals(ContactKind.PHONE, ContactData.detect("987 654 321 o ana@correo.pe"))
    }
}
