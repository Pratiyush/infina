import unittest
from caller import consent
class Consent(unittest.TestCase):
    def test_yes(self):
        for t in ["Yes.", "Yeah, sure.", "Okay, go ahead", "No problem", "Ja, klar!", "Ja, wer ist da?", "Kein Problem", "हाँ, ठीक है", "जी हाँ", "Haan, theek hai"]: self.assertIs(consent(t), True, t)
    def test_no(self):
        for t in ["No.", "No, thank you", "Please don't", "Yes but do not record", "Nein", "Lieber nicht", "नहीं", "मत कीजिए", "Nahi", "I'm not okay with that"]: self.assertIs(consent(t), False, t)
    def test_unclear(self):
        for t in ["", "Hello?", "Okay, who is this?", "Wer ist da?", "कौन बोल रहा है?", "I'm fine", "Pratiyush?"]: self.assertIsNone(consent(t), t)
unittest.main()
