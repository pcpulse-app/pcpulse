# Road scroll direction: the world must move down the screen as the car drives forward.
# Executed inside build_html.py after patch_bounds.py.

sub("    const off = ((bgOffset % period) + period) % period;",
"""    // الطريق بيمشي لتحت زي ما العربية بتجري لقدام
    const off = ((((tileH - bgOffset) % period) + period) % period);""", 'road scroll direction')

assert 'tileH - bgOffset' in html
