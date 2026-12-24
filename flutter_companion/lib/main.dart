import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:flutter/material.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'firebase_options.dart';
import 'data/workspace_repository.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await Firebase.initializeApp(options: DefaultFirebaseOptions.currentPlatform);
  runApp(const HitlerAiFlutterApp());
}

class HitlerAiFlutterApp extends StatelessWidget {
  const HitlerAiFlutterApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'HELIX',
    debugShowCheckedModeBanner: false,
    theme: ThemeData.dark(useMaterial3: true).copyWith(
      scaffoldBackgroundColor: const Color(0xFF07090D),
      colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFFFF624F), brightness: Brightness.dark),
    ),
    home: const FirebaseStatusScreen(),
  );
}

class FirebaseStatusScreen extends StatefulWidget {
  const FirebaseStatusScreen({super.key});
  @override
  State<FirebaseStatusScreen> createState() => _FirebaseStatusScreenState();
}

class _FirebaseStatusScreenState extends State<FirebaseStatusScreen> {
  String _status = 'Firebase initialized';
  bool _working = false;

  Future<void> _googleSignIn() async {
    setState(() { _working = true; _status = 'Connecting Google account…'; });
    try {
      await GoogleSignIn.instance.initialize(
        serverClientId: '365675848704-0ms6fi6g5k1pv319q9ap47cf43imt5dp.apps.googleusercontent.com',
      );
      final account = await GoogleSignIn.instance.authenticate();
      final tokens = account.authentication;
      final credential = GoogleAuthProvider.credential(idToken: tokens.idToken);
      await FirebaseAuth.instance.signInWithCredential(credential);
      final chats = await WorkspaceRepository().listConversations();
      if (mounted) setState(() => _status = 'Signed in · ${chats.length} cloud conversations');
    } catch (e) {
      if (mounted) setState(() => _status = 'Sign-in needs Firebase Console setup: $e');
    } finally { if (mounted) setState(() => _working = false); }
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Center(child: ConstrainedBox(
      constraints: const BoxConstraints(maxWidth: 560),
      child: Padding(padding: const EdgeInsets.all(28), child: Column(
        mainAxisAlignment: MainAxisAlignment.center, crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Icon(Icons.hub_outlined, size: 42, color: Color(0xFFFF7867)),
          const SizedBox(height: 22),
          const Text('HELIX', style: TextStyle(fontSize: 13, letterSpacing: 4, color: Color(0xFFFF7867))),
          const SizedBox(height: 8),
          const Text('Intelligence workspace', style: TextStyle(fontSize: 30, fontWeight: FontWeight.w700)),
          const SizedBox(height: 12),
          const Text('Flutter companion connected to Firebase project gen-lang-client-0422625744.'),
          const SizedBox(height: 24),
          Container(width: double.infinity, padding: const EdgeInsets.all(16), decoration: BoxDecoration(
            border: Border.all(color: const Color(0xFF383B44)), borderRadius: BorderRadius.circular(14),
          ), child: Text(_status)),
          const SizedBox(height: 18),
          FilledButton.icon(onPressed: _working ? null : _googleSignIn,
            icon: const Icon(Icons.login), label: Text(_working ? 'Connecting…' : 'Continue with Google')),
          const SizedBox(height: 12),
          const Text('Firestore uses the existing named workspace database and user-scoped security rules.',
            style: TextStyle(color: Colors.white60, fontSize: 12)),
        ],
      )),
    )),
  );
}
