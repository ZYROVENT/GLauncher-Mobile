-- Tabla para el apartado "WHAT'S NEW?" de GLauncher Mobile
-- Ejecuta este script en el SQL Editor de tu proyecto Supabase.

CREATE TABLE IF NOT EXISTS public.whats_new (
    id UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    version TEXT NOT NULL,
    title TEXT NOT NULL,
    summary TEXT NOT NULL,
    category TEXT NOT NULL DEFAULT 'update', -- 'update', 'feature', 'fix', 'news'
    published_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Habilitar Row Level Security (lectura pública para el launcher)
ALTER TABLE public.whats_new ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Lectura publica de whats_new" ON public.whats_new;
CREATE POLICY "Lectura publica de whats_new"
    ON public.whats_new
    FOR SELECT
    TO anon, authenticated
    USING (published_at <= now());

-- Registros iniciales de ejemplo
INSERT INTO public.whats_new (version, title, summary, category)
VALUES
    ('1.1', 'GMusic en segundo plano', 'Audio estable con pantalla apagada usando WakeLock, WifiLock y AudioFocus.', 'feature'),
    ('1.1', 'Auto-Updater GitHub', 'Detección automática de nuevas versiones y descarga directa por arquitectura (ARM64/ARM32/x86_64).', 'update'),
    ('1.1', 'Controles & LAN Host', 'Soporte multi-touch para cámara y botones, y servidor LAN automático.', 'fix');
