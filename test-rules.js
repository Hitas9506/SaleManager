const { initializeTestEnvironment, RulesTestEnvironment } = require('@firebase/rules-unit-testing');
const { readFileSync } = require('fs');
const { resolve } = require('path');

const projectId = 'hitas-shop';
const rules = readFileSync(resolve(__dirname, 'firestore.rules'), 'utf8');

let testEnv;
let failures = 0;
function pass(msg) { console.log(`   ✅ PASS: ${msg}`); }
function fail(msg) { failures++; console.log(`   ❌ FAIL: ${msg}`); }

async function setup() {
  testEnv = await initializeTestEnvironment({
    projectId,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8080,
    },
  });
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection('stores/test/members').doc('member-uid').set({ role: 'owner' });
  });
}

async function teardown() {
  await testEnv.cleanup();
}

// Helper to create authenticated context
function auth(uid) {
  return testEnv.authenticatedContext(uid);
}

// Helper to create unauthenticated context
function unauth() {
  return testEnv.unauthenticatedContext();
}

async function runTests() {
  await setup();
  
  console.log('\n=== FIRESTORE RULES TESTS ===\n');

  // Test 1: Unauthenticated access denied
  console.log('1. Unauthenticated access denied');
  try {
    const db = unauth().firestore();
    await db.collection('stores/test/sales').doc('test').set({ number: 'test' });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 2: Non-member denied
  console.log('\n2. Non-member user denied');
  try {
    const db = auth('non-member-uid').firestore();
    await db.collection('stores/test/sales').doc('test').set({ number: 'test' });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 3: Member can read/write products
  console.log('\n3. Member can read/write products');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/products').doc('p1').set({ 
      name: 'Test', 
      category: 'Test',
      units: [{ id: 'u1', name: 'cái', factor: 1 }],
      purchaseUnitId: 'u1',
      stockBase: 0,
      stockValue: 0,
      prices: [{ unitId: 'u1', tier: 'RETAIL', kind: 'FIXED', value: 10000 }],
      supplierCodes: {},
      specs: {},
      schemaVersion: 1,
      currentCost: null
    });
    console.log('   ✅ PASS: Member write allowed');
  } catch (e) {
    console.log(`   ❌ FAIL: ${e.message}`);
  }

  // Test 4: Member can read sales
  console.log('\n4. Member can read sales');
  try {
    const db = auth('member-uid').firestore();
    const snap = await db.collection('stores/test/sales').doc('test').get();
    console.log('   ✅ PASS: Member read allowed');
  } catch (e) {
    console.log(`   ❌ FAIL: ${e.message}`);
  }

  // Test 5: Invoice create with matching ID
  console.log('\n5. Invoice create with matching number == invoiceId');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD123').set({
      number: 'HD123',
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 10000,
      debt: 0,
      createdAt: new Date()
    });
    console.log('   ✅ PASS: Create allowed when number matches doc ID');
  } catch (e) {
    console.log(`   ❌ FAIL: ${e.message}`);
  }

  // Test 6: Invoice create with MISMATCHING number denied
  console.log('\n6. Invoice create with mismatching number denied');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD123').set({
      number: 'HD456',  // MISMATCH!
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 10000,
      debt: 0,
      createdAt: new Date()
    });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 7: Invoice update - even paid/debt denied (create-only)
  console.log('\n7. Invoice update - paid/debt denied (create-only)');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD789').set({
      number: 'HD789',
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 5000,
      debt: 5000,
      createdAt: new Date()
    });
    await db.collection('stores/test/sales').doc('HD789').update({
      paid: 10000,
      debt: 0
    });
    fail('Should have been denied');
  } catch (e) {
    pass('paid/debt update denied as expected');
  }

  // Test 8: Invoice update - immutable fields denied
  console.log('\n8. Invoice update - immutable fields denied (number)');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD999').set({
      number: 'HD999',
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 10000,
      debt: 0,
      createdAt: new Date()
    });
    // Try to change number
    await db.collection('stores/test/sales').doc('HD999').update({
      number: 'HD999-CHANGED'
    });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 9: Invoice update - lines denied
  console.log('\n9. Invoice update - lines denied');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD998').set({
      number: 'HD998',
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 10000,
      debt: 0,
      createdAt: new Date()
    });
    await db.collection('stores/test/sales').doc('HD998').update({
      lines: [{ productId: 'p1', qty: 1 }]
    });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 10: Movement create requires matching invoice in same batch
  console.log('\n10. Movement create - SALE type requires matching sale invoice in same batch');
  try {
    const db = auth('member-uid').firestore();
    const b = db.batch();
    b.set(db.collection('stores/test/sales').doc('HDMOV1'), {
      number: 'HDMOV1',
      customerId: 'c1',
      customerName: 'Test',
      tier: 'RETAIL',
      lines: [],
      total: 10000,
      paid: 10000,
      debt: 0,
      createdAt: new Date()
    });
    b.set(db.collection('stores/test/movements').doc('HDMOV1_p1'), {
      productId: 'p1',
      type: 'SALE',
      deltaBase: -1,
      deltaValue: -10000,
      refId: 'HDMOV1',
      note: '',
      createdAt: new Date()
    });
    await b.commit();
    pass('Movement allowed when sale invoice created in same batch');
  } catch (e) {
    fail(e.message);
  }

  // Test 11: Movement create - SALE type denied without invoice
  console.log('\n11. Movement create - SALE type denied without matching invoice');
  try {
    const db = auth('member-uid').firestore();
    // No sale invoice with refId HDMOV2
    await db.collection('stores/test/movements').doc('mov2').set({
      productId: 'p1',
      type: 'SALE',
      deltaBase: -1,
      deltaValue: -10000,
      refId: 'HDBOGUS',  // Does not exist
      note: '',
      createdAt: new Date()
    });
    console.log('   ❌ FAIL: Should have been denied');
  } catch (e) {
    console.log('   ✅ PASS: Denied as expected');
  }

  // Test 12: Movement create - PURCHASE type requires matching purchase invoice in same batch
  console.log('\n12. Movement create - PURCHASE type requires matching purchase invoice in same batch');
  try {
    const db = auth('member-uid').firestore();
    const b = db.batch();
    b.set(db.collection('stores/test/purchases').doc('NHMOV1'), {
      number: 'NHMOV1',
      supplierId: 's1',
      supplierName: 'Test Supplier',
      lines: [],
      total: 50000,
      paid: 50000,
      debt: 0,
      createdAt: new Date()
    });
    b.set(db.collection('stores/test/movements').doc('NHMOV1_p1'), {
      productId: 'p1',
      type: 'PURCHASE',
      deltaBase: 10,
      deltaValue: 50000,
      refId: 'NHMOV1',
      note: '',
      createdAt: new Date()
    });
    await b.commit();
    pass('Movement allowed when purchase invoice created in same batch');
  } catch (e) {
    fail(e.message);
  }

  // Test 13: Movement direct write with invalid type denied
  console.log('\n13. Movement direct write with invalid type denied');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/movements').doc('mov4').set({
      productId: 'p1',
      type: 'BOGUS',
      deltaBase: 1,
      deltaValue: 10000,
      refId: 'HDMOV1',
      note: '',
      createdAt: new Date()
    });
    fail('Should have been denied');
  } catch (e) {
    pass('Denied as expected');
  }

  // Test 14: Members document read allowed, write denied
  console.log('\n14. Members document - read allowed, write denied');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/members').doc('member-uid').get();
    console.log('   ✅ PASS: Read allowed');
  } catch (e) {
    console.log(`   ❌ FAIL read: ${e.message}`);
  }
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/members').doc('hacker').set({ role: 'admin' });
    console.log('   ❌ FAIL: Write should be denied');
  } catch (e) {
    console.log('   ✅ PASS: Write denied as expected');
  }

  // Test 15: Customers/Suppliers/Payments read/write allowed for member
  console.log('\n15. Customers/Suppliers/Payments read/write allowed');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/customers').doc('c1').set({ name: 'Test', balance: 0 });
    await db.collection('stores/test/suppliers').doc('s1').set({ name: 'Supplier', balance: 0 });
    await db.collection('stores/test/payments').doc('pay1').set({ 
      type: 'CUSTOMER', partyId: 'c1', amount: 1000, note: '', createdAt: new Date() 
    });
    console.log('   ✅ PASS: Read/write allowed');
  } catch (e) {
    console.log(`   ❌ FAIL: ${e.message}`);
  }

  // Test 16: Invoice cannot be updated, not even paid or debt
  console.log('\n16. Invoice cannot be updated, not even paid or debt');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/sales').doc('HD5').set({ number: 'HD5', total: 1000, schemaVersion: 1 });
    let blocked = false;
    try {
      await db.collection('stores/test/sales').doc('HD5').update({ paid: 1 });
    } catch (_) {
      blocked = true;
    }
    if (blocked) pass('Invoice update blocked'); else fail('Invoice update should fail');
  } catch (e) {
    fail(e.message);
  }

  // Test 17: Payment is create-only with a positive amount
  console.log('\n17. Payment is create-only with a positive amount');
  try {
    const db = auth('member-uid').firestore();
    let rejectedZero = false;
    try { await db.collection('stores/test/payments').doc('p0').set({ amount: 0, schemaVersion: 1 }); } catch (_) { rejectedZero = true; }
    await db.collection('stores/test/payments').doc('p_pos').set({ amount: 5, schemaVersion: 1 });
    let rejectedOverwrite = false;
    try { await db.collection('stores/test/payments').doc('p_pos').set({ amount: 5, schemaVersion: 1 }); } catch (_) { rejectedOverwrite = true; }
    if (rejectedZero && rejectedOverwrite) pass('Payment create-only positive amount enforced');
    else fail('Payment validation failed');
  } catch (e) {
    fail(e.message);
  }

  // Test 18: Purchase movement needs its purchase in the same batch
  console.log('\n18. Purchase movement needs its purchase in the same batch');
  try {
    const db = auth('member-uid').firestore();
    await db.collection('stores/test/movements').doc('NH1_p1').set({
      type: 'PURCHASE', refId: 'NH1', productId: 'p1', schemaVersion: 1,
    });
    fail('Standalone purchase movement should be denied');
  } catch (e) {
    pass('Standalone purchase movement denied');
  }

  // Test 19: A sale touching 8 products stays under the access-call limit
  console.log('\n19. A sale touching 8 products stays under the access-call limit');
  try {
    const db = auth('member-uid').firestore();
    const b = db.batch();
    b.set(db.collection('stores/test/sales').doc('HD8'), { number: 'HD8', total: 1000, schemaVersion: 1 });
    for (let i = 1; i <= 8; i++) {
      b.set(db.collection('stores/test/products').doc(`q${i}`), { name: `q${i}`, schemaVersion: 1 });
      b.set(db.collection('stores/test/movements').doc(`HD8_q${i}`), {
        type: 'SALE', refId: 'HD8', productId: `q${i}`, schemaVersion: 1,
      });
    }
    b.set(db.collection('stores/test/customers').doc('c8'), { name: 'B', balance: 5, schemaVersion: 1 });
    await b.commit();
    pass('8-product sale batch committed under access-call limit');
  } catch (e) {
    fail(e.message);
  }

  await teardown();
  console.log(`\n=== ALL TESTS COMPLETED (failures=${failures}) ===`);
  if (failures > 0) process.exitCode = 1;
}

runTests().catch((err) => {
  console.error(err);
  process.exitCode = 1;
});