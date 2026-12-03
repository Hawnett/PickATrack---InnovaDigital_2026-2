package pe.pickadeli.tracking.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CameraAccessTest {

    @Test
    fun resolve() {
        assertEquals(CameraAccess.GRANTED, CameraAccess.resolve(granted = true, askedBefore = false, showRationale = false))
        assertEquals(CameraAccess.GRANTED, CameraAccess.resolve(granted = true, askedBefore = true, showRationale = true))
        assertEquals(CameraAccess.NOT_ASKED, CameraAccess.resolve(granted = false, askedBefore = false, showRationale = true))
        assertEquals(CameraAccess.DENIED, CameraAccess.resolve(granted = false, askedBefore = true, showRationale = true))
        assertEquals(CameraAccess.BLOCKED, CameraAccess.resolve(granted = false, askedBefore = true, showRationale = false))
    }

    @Test
    fun permissionMessages() {
        assertNull(ScannerTexts.permission(CameraAccess.GRANTED))
        assertEquals("Permitir cámara", ScannerTexts.permission(CameraAccess.NOT_ASKED)!!.action)
        assertEquals("Intentar de nuevo", ScannerTexts.permission(CameraAccess.DENIED)!!.action)
        assertEquals("Abrir Ajustes", ScannerTexts.permission(CameraAccess.BLOCKED)!!.action)
    }
}
